package be.imgn.ecs.internal;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.concurrent.atomic.AtomicIntegerArray;
import java.util.concurrent.locks.LockSupport;
import org.jspecify.annotations.Nullable;

/// The parallel scheduler of an engine with workers, shared by its parallel groups and by the one-node ticks of
/// `@Parallel` systems elsewhere: it runs a [TickGraph] on the thread that ticks and the workers, its participants.
///
/// **Tick start.** The thread that ticks resets the predecessor counts from the graph's, the ready queue's slots to
/// `-1`, its head and tail, the remaining-node counter and the registry of chunked nodes; completes the keyless roots
/// inline, queueing what they release, and queues the other roots; then opens the tick: it writes a new epoch with the
/// open bit into the join word, the release that publishes all of it, and wakes up to `k - 1` parked participants for
/// the `k` nodes queued. Nothing is woken before the tick opens, since a worker woken then would find it closed.
///
/// **Finding work.** A participant loops over (1) the registry, claiming a chunk of any open node, (2) the ready
/// queue, reading the slot at its head and advancing the head by a compare-and-set only once that slot is published,
/// and (3) the remaining counter: at zero, the tick is over for it. With nothing found it spins a bounded number of
/// rounds, then writes the epoch into its padded parked slot, checks (1) to (3) once more, and parks. A worker leaves
/// the tick before it parks, and joins again when it is woken, so the end of a tick never waits for a worker's unpark.
///
/// **Completion and waking.** Completing a node applies its flush if it has one, releases its successors (completing
/// the keyless ones inline) and queues the others; publishing `k` nodes, or opening a node of `c` chunks, wakes up to
/// `k - 1` (or `c - 1`) parked participants, scanning their parked slots in participant order: the publisher takes
/// one itself. The completion that brings the remaining counter to zero wakes the thread that ticks if it parked.
///
/// **Joining.** A worker takes part by a compare-and-set on the join word that adds one to the joined count, and
/// succeeds only for the epoch it saw and while the open bit is set; it subtracts one when it leaves. Once the
/// remaining counter is zero, or a participant failed, the thread that ticks waits until the count is zero and clears
/// the open bit; that acquire, paired with each leave's release, makes everything the workers wrote visible. Between
/// ticks, workers spin on the join word, then park with `-1` in their slot, so the end of a tick never wakes them.
///
/// **Failures.** A participant whose node or chunk throws, which its [Guard] catches, stores the throwable in its
/// padded failure slot, writes its index into the padded `first` word if it is still `-1`, sets the failed flag and
/// wakes the thread that ticks. Participants check the flag before taking a node or a chunk, so none starts; each
/// leaves once the node or chunk it runs returns. The first failure recorded is rethrown on the thread that ticks, the
/// others added to it as suppressed in
/// participant order.
final class ParallelTick {

    private static final VarHandle SLOTS = MethodHandles.arrayElementVarHandle(long[].class);
    // Per-participant slots of 16 longs or 32 references, slot i at (i + 1) * stride, with one more stride at the
    // end: no slot shares a cache line with another, with the array header, or with the object after the array.
    private static final int LONG_STRIDE = 16;
    private static final int REFERENCE_STRIDE = 32;
    private static final long BETWEEN_TICKS = -1L;
    private static final int DEFAULT_SPINS = 1 << 12;
    // The pause between two checks of a closing tick once spinning is over: a worker still finishes a chunk.
    private static final long CLOSE_PAUSE_NANOS = 10_000L;

    static {
        // A call through a var handle is linked the first time it runs, which allocates on the thread running it. Some
        // of the slot accesses run only on rare paths of a tick, so each access mode is linked here, once, when the
        // engine is built.
        var scratch = new long[1];
        setSlot(scratch, 0, BETWEEN_TICKS);
        if (getSlot(scratch, 0) != BETWEEN_TICKS || !casSlot(scratch, 0, BETWEEN_TICKS, 0L)) {
            throw new ExceptionInInitializerError("The parked slots cannot be accessed");
        }
    }

    private final int participants;
    private final Thread[] threads;
    private final long[] parked;
    private final @Nullable Throwable[] failures;
    private final Step[] steps;
    private final PaddedInt head = new PaddedInt(0);
    private final PaddedInt tail = new PaddedInt(0);
    private final PaddedInt remaining = new PaddedInt(0);
    private final PaddedInt first = new PaddedInt(-1);
    private final PaddedJoin join = new PaddedJoin();
    // Every unpark, counted for the tests of the wake rule; written only when a participant is woken.
    private final PaddedInt unparks = new PaddedInt(0);
    private AtomicIntegerArray pending = new AtomicIntegerArray(1);
    private AtomicIntegerArray queue = new AtomicIntegerArray(1);
    private volatile boolean stopping;
    private int spins = DEFAULT_SPINS;
    // While the thread that ticks completes the keyless roots, before the tick opens: completions then count what they
    // publish instead of waking, and the opening wakes for all of it once workers can join.
    private boolean opening;
    private int deferred;

    // The tick's state, written by the thread that ticks before the open release, read by workers after their join.
    private @Nullable TickGraph graph;
    private float delta;
    private int epoch;

    /// Creates the scheduler of a number of workers; their threads are given later, through [#worker(int, Thread)].
    ///
    /// @param workers the number of workers
    ParallelTick(int workers) {
        participants = workers + 1;
        threads = new Thread[participants];
        parked = new long[(participants + 1) * LONG_STRIDE];
        failures = new Throwable[(participants + 1) * REFERENCE_STRIDE];
        steps = new Step[participants];
        for (var participant = 0; participant < participants; participant++) {
            steps[participant] = new Step(participant);
        }
    }

    /// Returns the number of participants: the workers and the thread that ticks.
    int participants() {
        return participants;
    }

    /// Gives a worker its thread, before the thread starts.
    void worker(int worker, Thread thread) {
        threads[worker + 1] = thread;
    }

    /// Sizes the scheduler's arrays for a graph; at engine build, for every graph it will run.
    void prepare(TickGraph graph) {
        if (graph.size() > pending.length()) {
            pending = new AtomicIntegerArray(graph.size());
            queue = new AtomicIntegerArray(graph.size());
        }
    }

    /// Sets the number of spin rounds before a participant parks; for tests, 0 parks at once.
    void spins(int spins) {
        this.spins = spins;
    }

    /// Returns the number of unparks so far; for tests of the wake rule.
    int unparks() {
        return unparks.get();
    }

    /// Returns the number of workers in the current tick; for tests, 0 once a tick returned.
    int joined() {
        return JoinWord.joined(join.word());
    }

    /// Runs a graph on the participants, the calling thread being the thread that ticks; returns once every node
    /// completed and every worker left the tick.
    ///
    /// @throws RuntimeException or [Error] the first throwable a participant caught, the others suppressed
    void run(TickGraph graph, float delta) {
        this.graph = graph;
        this.delta = delta;
        threads[0] = Thread.currentThread();
        var nodes = graph.size();
        for (var node = 0; node < nodes; node++) {
            pending.setPlain(node, graph.predecessors()[node]);
            queue.setPlain(node, -1);
        }
        head.plain(0);
        tail.plain(0);
        remaining.plain(nodes);
        first.plain(-1);
        join.failed(false);
        for (var node : graph.registry()) {
            node.reset();
        }
        // Keyless roots complete inline: no user code runs, nothing throws. Nothing is woken before the tick opens: a
        // worker woken then would see it closed and park again.
        opening = true;
        deferred = 0;
        var queued = 0;
        for (var root : graph.roots()) {
            if (graph.nodes()[root].kind() == TickNode.KEYLESS) {
                complete(0, root);
            } else {
                queue.setPlain(tail.plain(), root);
                tail.plain(tail.plain() + 1);
                queued++;
            }
        }
        opening = false;
        queued += deferred;
        if (remaining.plain() == 0 || join.failed()) {
            finish(graph);
            return;
        }
        epoch = epoch == Integer.MAX_VALUE ? 1 : epoch + 1;
        join.open(epoch);
        wake(queued - 1, 0);
        participate();
        close();
        finish(graph);
    }

    /// Runs a worker until [#stop()]: it waits for ticks between them, and takes part in each it sees open.
    void work(int participant) {
        var seen = 0;
        var spun = 0;
        while (!stopping) {
            var word = join.word();
            var current = JoinWord.epoch(word);
            if (current != seen && JoinWord.isOpen(word)) {
                if (!join.join(word)) {
                    continue;
                }
                spun = 0;
                if (participate(participant, current)) {
                    seen = current;
                } else {
                    park(participant, current);
                }
                continue;
            }
            if (spun < spins) {
                spun++;
                Thread.onSpinWait();
                continue;
            }
            setSlot(parked, slot(participant), BETWEEN_TICKS);
            word = join.word();
            if (!stopping && !(JoinWord.epoch(word) != seen && JoinWord.isOpen(word))) {
                park(participant, BETWEEN_TICKS);
            } else {
                casSlot(parked, slot(participant), BETWEEN_TICKS, 0L);
            }
            spun = 0;
        }
    }

    /// Stops the workers: each returns from [#work(int)] once it sees it, waking if it parked.
    void stop() {
        stopping = true;
        for (var participant = 1; participant < participants; participant++) {
            var thread = threads[participant];
            if (thread != null) {
                LockSupport.unpark(thread);
            }
        }
    }

    // The thread that ticks: works until the remaining counter is zero or a participant failed, parking when idle.
    private void participate() {
        var spun = 0;
        while (!join.failed()) {
            if (claimChunk(0) || takeNode(0)) {
                spun = 0;
                continue;
            }
            if (remaining.get() == 0) {
                return;
            }
            if (spun < spins) {
                spun++;
                Thread.onSpinWait();
                continue;
            }
            var mark = (long) epoch;
            setSlot(parked, slot(0), mark);
            if (!join.failed() && !claimable() && !queued() && remaining.get() != 0) {
                LockSupport.park(this);
            }
            casSlot(parked, slot(0), mark, 0L);
            spun = 0;
        }
    }

    // A worker in a tick it joined: returns true once the tick is over for it, having left it, or false once it
    // left the tick to park, with the epoch in its parked slot.
    private boolean participate(int participant, int current) {
        var spun = 0;
        while (true) {
            if (join.failed()) {
                join.leave();
                return true;
            }
            if (claimChunk(participant) || takeNode(participant)) {
                spun = 0;
                continue;
            }
            if (remaining.get() == 0) {
                join.leave();
                return true;
            }
            if (spun < spins) {
                spun++;
                Thread.onSpinWait();
                continue;
            }
            var mark = (long) current;
            setSlot(parked, slot(participant), mark);
            if (join.failed() || claimable() || queued() || remaining.get() == 0) {
                casSlot(parked, slot(participant), mark, 0L);
                spun = 0;
                continue;
            }
            join.leave();
            return false;
        }
    }

    // Parks a worker whose parked slot holds a mark, unless a waker cleared it already; an interrupted worker still
    // parks: only stop() stops it.
    private void park(int participant, long mark) {
        Thread.interrupted();
        if (getSlot(parked, slot(participant)) == mark && !stopping) {
            LockSupport.park(this);
        }
        casSlot(parked, slot(participant), mark, 0L);
    }

    // Wakes up to count parked participants other than the caller, scanning their slots in participant order; a
    // slot is claimed by clearing it, so each participant is woken once.
    private void wake(int count, int caller) {
        var woken = 0;
        for (var participant = 0; participant < participants && woken < count; participant++) {
            if (participant == caller) {
                continue;
            }
            var index = slot(participant);
            var mark = getSlot(parked, index);
            if (mark != 0L && casSlot(parked, index, mark, 0L)) {
                unparks.incrementAndGet();
                LockSupport.unpark(threads[participant]);
                woken++;
            }
        }
    }

    // Wakes the thread that ticks if it parked in this tick.
    private void wakeTicking() {
        var mark = (long) epoch;
        if (getSlot(parked, slot(0)) == mark && casSlot(parked, slot(0), mark, 0L)) {
            unparks.incrementAndGet();
            LockSupport.unpark(threads[0]);
        }
    }

    private boolean claimChunk(int participant) {
        var registry = current().registry();
        for (var i = 0; i < registry.length; i++) {
            var node = registry[i];
            // The claim counter first: its volatile read orders the chunk count written before its publication.
            if (node.claim().get() >= node.chunks() || join.failed()) {
                continue;
            }
            var chunk = node.claim().getAndIncrement();
            if (chunk >= node.chunks()) {
                continue;
            }
            steps[participant].chunk(i, chunk);
            return true;
        }
        return false;
    }

    // Runs a claimed chunk; the chunk that finishes the node completes it.
    private void runChunk(int participant, int index, int chunk) {
        var graph = current();
        var node = graph.registry()[index];
        node.runChunk(participant, chunk);
        if (node.finished().incrementAndGet() == node.chunks()) {
            complete(participant, graph.registryNodes()[index]);
        }
    }

    private boolean takeNode(int participant) {
        var graph = current();
        var size = graph.size();
        while (true) {
            var at = head.get();
            if (at >= size) {
                return false;
            }
            var node = queue.get(at);
            if (node < 0) {
                return false;
            }
            if (head.compareAndSet(at, at + 1)) {
                if (!join.failed()) {
                    steps[participant].start(node);
                }
                return true;
            }
        }
    }

    private void start(int participant, int node) {
        var tickNode = current().nodes()[node];
        if (tickNode instanceof ChunkedNode chunked) {
            var chunks = chunked.open(participant, delta);
            if (chunks == 0) {
                complete(participant, node);
            } else {
                chunked.chunks(chunks);
                chunked.claim().set(0);
                wake(chunks - 1, participant);
            }
        } else {
            tickNode.run(participant, delta);
            complete(participant, node);
        }
    }

    // Completes a node on the participant that finished it: its own completion, its flush, then its successors.
    private void complete(int participant, int node) {
        var graph = current();
        var tickNode = graph.nodes()[node];
        tickNode.completed(participant);
        if (tickNode instanceof ChunkedNode chunked) {
            chunked.done(true);
        }
        var flush = graph.flush();
        if (flush != null && graph.flushes()[node]) {
            flush.flush(node);
        }
        var published = 0;
        var start = graph.successorStart();
        var successors = graph.successors();
        for (var i = start[node]; i < start[node + 1]; i++) {
            var successor = successors[i];
            if (pending.decrementAndGet(successor) == 0) {
                if (graph.nodes()[successor].kind() == TickNode.KEYLESS) {
                    complete(participant, successor);
                } else {
                    queue.set(tail.getAndIncrement(), successor);
                    published++;
                }
            }
        }
        if (opening) {
            deferred += published;
        } else if (published > 1) {
            wake(published - 1, participant);
        }
        if (remaining.decrementAndGet() == 0) {
            wakeTicking();
        }
    }

    private void fail(int participant, Throwable failure) {
        failures[(participant + 1) * REFERENCE_STRIDE] = failure;
        first.compareAndSet(-1, participant);
        join.failed(true);
        wakeTicking();
    }

    // Whether a chunk of an open node is left to claim.
    private boolean claimable() {
        for (var node : current().registry()) {
            if (node.claim().get() < node.chunks()) {
                return true;
            }
        }
        return false;
    }

    // Whether the ready queue's head slot is published.
    private boolean queued() {
        var at = head.get();
        return at < current().size() && queue.get(at) >= 0;
    }

    // Waits until no worker is in the tick, then clears the open bit.
    private void close() {
        var spun = 0;
        while (true) {
            var word = join.word();
            if (JoinWord.joined(word) == 0 && join.close(word)) {
                return;
            }
            if (spun++ < spins) {
                Thread.onSpinWait();
            } else {
                LockSupport.parkNanos(this, CLOSE_PAUSE_NANOS);
            }
        }
    }

    // After the tick: rethrows the first failure, the others suppressed, once the nodes it opened ended.
    private void finish(TickGraph graph) {
        this.graph = null;
        if (!join.failed()) {
            return;
        }
        for (var node : graph.registry()) {
            if (node.claim().plain() != ChunkedNode.CLOSED && !node.done()) {
                node.abandon();
            }
        }
        // Every slot is cleared and the failed flag reset before anything can throw, so no failure outlives its tick;
        // a throwable recorded by several participants (one instance thrown twice) is reported once.
        var index = first.plain();
        @Nullable Throwable[] recorded = new Throwable[participants];
        for (var participant = 0; participant < participants; participant++) {
            recorded[participant] = failures[(participant + 1) * REFERENCE_STRIDE];
            failures[(participant + 1) * REFERENCE_STRIDE] = null;
        }
        join.failed(false);
        var failure = recorded[index];
        if (failure != null) {
            var reported = Collections.<Throwable>newSetFromMap(new IdentityHashMap<>());
            reported.add(failure);
            for (var other : recorded) {
                if (other != null && reported.add(other)) {
                    failure.addSuppressed(other);
                }
            }
        }
        if (failure instanceof RuntimeException exception) {
            throw exception;
        }
        if (failure instanceof Error error) {
            throw error;
        }
        throw new IllegalStateException("A system threw a checked exception", failure);
    }

    private TickGraph current() {
        var graph = this.graph;
        if (graph == null) {
            throw new IllegalStateException("No tick runs");
        }
        return graph;
    }

    private static long getSlot(long[] slots, int index) {
        return (long) SLOTS.getVolatile(slots, index);
    }

    private static void setSlot(long[] slots, int index, long mark) {
        SLOTS.setVolatile(slots, index, mark);
    }

    private static boolean casSlot(long[] slots, int index, long expected, long mark) {
        return SLOTS.compareAndSet(slots, index, expected, mark);
    }

    private static int slot(int participant) {
        return (participant + 1) * LONG_STRIDE;
    }

    // What a participant runs, a node or a chunk, through its guard: a throwable fails the tick, not the thread.
    // What it runs is written in a padded cell, since each participant writes its own on every hand-off; the step and
    // its guard are read-only, and the guard's task is padded after its fields.
    private final class Step implements Runnable {
        private final int participant;
        private final PaddedStep cell = new PaddedStep();
        private final Guard guard = new Guard(this);

        Step(int participant) {
            this.participant = participant;
        }

        void start(int node) {
            cell.node(node);
            execute();
        }

        void chunk(int registry, int chunk) {
            cell.chunk(registry, chunk);
            execute();
        }

        @Override
        public void run() {
            var cell = this.cell;
            if (cell.registry() < 0) {
                ParallelTick.this.start(participant, cell.node());
            } else {
                runChunk(participant, cell.registry(), cell.chunk());
            }
        }

        private void execute() {
            var failure = guard.run();
            if (failure != null) {
                fail(participant, failure);
            }
        }
    }
}
