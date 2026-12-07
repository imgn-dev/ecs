package be.imgn.ecs.benchmarks.parallel;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.locks.LockSupport;
import org.jspecify.annotations.Nullable;

/// The hand-written parallel baselines' threads: the calling thread and `participants - 1` platform threads, which
/// spin then park between runs, as the engine's workers do. A run either splits rows into the engine's chunks
/// (`max(1024, ceil(rows / (4 * participants)))` rows each), claimed by every participant from one counter, or hands
/// task `i` to participant `i mod participants`; it returns once every participant is done, a spin-then-park
/// barrier. A run allocates nothing.
final class Crew implements AutoCloseable {

    /// The engine's smallest chunk.
    static final int MIN_CHUNK_ROWS = 1024;

    private static final int SPINS = 1 << 12;
    // Parked slots sixteen apart, 16 bytes or more, so no two participants' slots share a cache line.
    private static final int SLOT = 16;
    private static final int PIECES = 4;
    private static final VarHandle PARKED = MethodHandles.arrayElementVarHandle(boolean[].class);

    private final int participants;
    private final Thread[] workers;
    // One slot per participant, SLOT apart; slot 0 is the caller's.
    private final boolean[] parked;
    private final Counter next = new Counter();
    private final Counter remaining = new Counter();
    private final Thread caller;
    private volatile int epoch;
    // The caller's copy of the epoch: only the caller writes it.
    private int published;
    private volatile boolean stopping;
    private @Nullable Job job;
    private int rows;
    private int chunkRows;
    private int chunks;
    private boolean byTask;

    /// Starts the threads.
    ///
    /// @param participants the calling thread and the threads to start
    /// @param factory the factory of the threads
    Crew(int participants, ThreadFactory factory) {
        this.participants = participants;
        caller = Thread.currentThread();
        parked = new boolean[participants * SLOT];
        workers = new Thread[participants - 1];
        for (var i = 0; i < workers.length; i++) {
            var participant = i + 1;
            var thread = factory.newThread(() -> work(participant));
            workers[i] = thread;
            thread.start();
        }
    }

    /// Returns the rows of a chunk over `rows` rows, as the engine sizes it.
    ///
    /// @param rows the rows of the run
    /// @param participants the participants
    /// @return the rows of a chunk
    static int chunkRows(int rows, int participants) {
        var pieces = PIECES * participants;
        return Math.max(MIN_CHUNK_ROWS, (rows + pieces - 1) / pieces);
    }

    /// Runs `job` over `rows` rows split into chunks.
    ///
    /// @param job the job
    /// @param rows the rows
    void rows(Job job, int rows) {
        this.job = job;
        this.rows = rows;
        chunkRows = chunkRows(rows, participants);
        chunks = (rows + chunkRows - 1) / chunkRows;
        byTask = false;
        start(chunks);
    }

    /// Runs `job` once per task, task `i` on participant `i mod participants`.
    ///
    /// @param job the job
    /// @param tasks the tasks
    void tasks(Job job, int tasks) {
        this.job = job;
        this.rows = tasks;
        byTask = true;
        start(tasks);
    }

    private void start(int units) {
        if (participants == 1 || units == 0) {
            runShare(0);
            return;
        }
        next.set(0);
        remaining.set(participants);
        published++;
        epoch = published;
        for (var i = 1; i < participants; i++) {
            if ((boolean) PARKED.getVolatile(parked, i * SLOT)) {
                LockSupport.unpark(workers[i - 1]);
            }
        }
        runShare(0);
        if (remaining.decrementAndGet() != 0) {
            await();
        }
    }

    private void await() {
        for (var spin = 0; spin < SPINS; spin++) {
            if (remaining.get() == 0) {
                return;
            }
            Thread.onSpinWait();
        }
        while (remaining.get() != 0) {
            PARKED.setVolatile(parked, 0, true);
            if (remaining.get() != 0) {
                LockSupport.park(this);
            }
            PARKED.setVolatile(parked, 0, false);
        }
    }

    private void runShare(int participant) {
        var current = job;
        if (current == null) {
            return;
        }
        if (byTask) {
            for (var task = participant; task < rows; task += participants) {
                current.run(participant, task, task + 1);
            }
        } else if (participants == 1) {
            for (var from = 0; from < rows; from += chunkRows) {
                current.run(0, from, Math.min(rows, from + chunkRows));
            }
        } else {
            for (var chunk = next.getAndIncrement(); chunk < chunks; chunk = next.getAndIncrement()) {
                var from = chunk * chunkRows;
                current.run(participant, from, Math.min(rows, from + chunkRows));
            }
        }
    }

    private void work(int participant) {
        var seen = 0;
        while (!stopping) {
            if (epoch == seen) {
                waitFor(participant, seen);
                continue;
            }
            seen = epoch;
            runShare(participant);
            if (remaining.decrementAndGet() == 0 && (boolean) PARKED.getVolatile(parked, 0)) {
                LockSupport.unpark(caller);
            }
        }
    }

    private void waitFor(int participant, int seen) {
        for (var spin = 0; spin < SPINS; spin++) {
            if (epoch != seen || stopping) {
                return;
            }
            Thread.onSpinWait();
        }
        PARKED.setVolatile(parked, participant * SLOT, true);
        if (epoch == seen && !stopping) {
            LockSupport.park(this);
        }
        PARKED.setVolatile(parked, participant * SLOT, false);
    }

    /// Stops and joins the threads.
    @Override
    public void close() {
        stopping = true;
        for (var worker : workers) {
            LockSupport.unpark(worker);
        }
        for (var worker : workers) {
            try {
                worker.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    /// The work of one run.
    interface Job {

        /// Runs rows `from` to `to` (exclusive), or task `from` when the run hands out tasks.
        ///
        /// @param participant the participant running it, 0 for the caller
        /// @param from the first row, or the task
        /// @param to the row after the last, or the task plus one
        void run(int participant, int from, int to);
    }

    // A counter with 128 bytes of padding on each side, so no other field shares its cache line.
    private static final class Counter {
        private static final VarHandle VALUE;

        static {
            try {
                VALUE = MethodHandles.lookup().findVarHandle(Counter.class, "value", int.class);
            } catch (ReflectiveOperationException e) {
                throw new ExceptionInInitializerError(e);
            }
        }

        private long unusedL0;
        private long unusedL1;
        private long unusedL2;
        private long unusedL3;
        private long unusedL4;
        private long unusedL5;
        private long unusedL6;
        private long unusedL7;
        private long unusedL8;
        private long unusedL9;
        private long unusedL10;
        private long unusedL11;
        private long unusedL12;
        private long unusedL13;
        private long unusedL14;
        private long unusedL15;
        private volatile int value;
        private long unusedR0;
        private long unusedR1;
        private long unusedR2;
        private long unusedR3;
        private long unusedR4;
        private long unusedR5;
        private long unusedR6;
        private long unusedR7;
        private long unusedR8;
        private long unusedR9;
        private long unusedR10;
        private long unusedR11;
        private long unusedR12;
        private long unusedR13;
        private long unusedR14;
        private long unusedR15;

        int get() {
            return value;
        }

        void set(int value) {
            this.value = value;
        }

        int getAndIncrement() {
            return (int) VALUE.getAndAdd(this, 1);
        }

        int decrementAndGet() {
            return (int) VALUE.getAndAdd(this, -1) - 1;
        }
    }
}
