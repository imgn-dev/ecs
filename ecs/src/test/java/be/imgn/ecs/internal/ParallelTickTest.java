package be.imgn.ecs.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicIntegerArray;
import java.util.concurrent.locks.LockSupport;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/// The parallel scheduler on simulated nodes: liveness on random graphs, the wake rule, parking, failures.
class ParallelTickTest {

    private static final int KINDS = 5;
    private final List<Workers> started = new ArrayList<>();

    @AfterEach
    void stopWorkers() {
        started.forEach(Workers::stop);
    }

    private ParallelTick scheduler(int workers) {
        var tick = new ParallelTick(workers);
        started.add(Workers.start(tick, Thread.ofPlatform().daemon().factory(), worker -> {}));
        return tick;
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5, 6, 7, 8})
    void everyTickReturnsWithEveryNodeCompletedOnce(int participants) {
        liveness(participants, 100_000, false, 1 << 12);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5, 6, 7, 8})
    void everyTickReturnsWithGapsBetweenTicks(int participants) {
        liveness(participants, 100_000, true, 1 << 12);
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 4, 8})
    void everyTickReturnsWhenParticipantsParkAtOnce(int participants) {
        liveness(participants, 100_000, false, 0);
    }

    // Random graphs of plain, keyless, inactive, non-firing and chunked nodes, chunked ones open several at once,
    // some with no chunk; after every tick each node completed once, each chunk ran once, and no worker is in the tick.
    private void liveness(int participants, int ticks, boolean gaps, int spins) {
        var tick = scheduler(participants - 1);
        tick.spins(spins);
        var random = new Random(20261207L + participants);
        var graphs = new ArrayList<SimulatedGraph>();
        for (var i = 0; i < 64; i++) {
            graphs.add(new SimulatedGraph(random, 1 + random.nextInt(24)));
        }
        for (var graph : graphs) {
            tick.prepare(graph.graph);
        }
        for (var t = 0; t < ticks; t++) {
            var graph = graphs.get(random.nextInt(graphs.size()));
            graph.clear();
            tick.run(graph.graph, 1f);
            assertThat(tick.joined()).isZero();
            graph.assertCompletedOnce();
            if (gaps && t % 1000 == 999) {
                LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(1));
            }
        }
    }

    @Test
    void openingATickWakesOneWorkerLessThanItsRoots() {
        var tick = scheduler(7);
        tick.spins(0);
        var graph = new SimulatedGraph(new int[] {1, 1, 1, 1}, new int[0][]);
        tick.prepare(graph.graph);
        awaitParked();
        var before = tick.unparks();
        tick.run(graph.graph, 1f);
        graph.assertCompletedOnce();
        // Three wakes at the opening; the thread that ticks may park and be woken once by the last completion.
        assertThat(tick.unparks() - before).isBetween(3, 4);
    }

    @Test
    void openingANodeOfChunksWakesOneWorkerLessThanItsChunks() {
        var tick = scheduler(7);
        tick.spins(0);
        var graph = new SimulatedGraph(new int[] {SimulatedGraph.CHUNKED}, new int[0][]);
        graph.chunks[0] = 5;
        tick.prepare(graph.graph);
        awaitParked();
        var before = tick.unparks();
        tick.run(graph.graph, 1f);
        graph.assertCompletedOnce();
        assertThat(tick.unparks() - before).isBetween(4, 5);
    }

    @Test
    void theEndOfATickWakesNoWorkerParkedBetweenTicks() {
        var tick = scheduler(3);
        var graph = new SimulatedGraph(new int[] {1}, new int[0][]);
        tick.prepare(graph.graph);
        var before = tick.unparks();
        for (var t = 0; t < 1000; t++) {
            tick.run(graph.graph, 1f);
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(1));
        }
        assertThat(tick.unparks() - before).isZero();
    }

    @Test
    void anInterruptedWorkerStillParks() throws InterruptedException, ReflectiveOperationException {
        var tick = new ParallelTick(2);
        var workers = Workers.start(tick, Thread.ofPlatform().daemon().factory(), worker -> {});
        started.add(workers);
        var graph = new SimulatedGraph(new int[] {1}, new int[0][]);
        tick.prepare(graph.graph);
        var clocks = new ThreadClocks();
        var cpu = new long[workers.threads().length];
        for (var w = 0; w < cpu.length; w++) {
            workers.threads()[w].interrupt();
        }
        Thread.sleep(50);
        for (var w = 0; w < cpu.length; w++) {
            cpu[w] = clocks.cpuTime(workers.threads()[w]);
        }
        var end = System.nanoTime() + TimeUnit.SECONDS.toNanos(1);
        while (System.nanoTime() < end) {
            tick.run(graph.graph, 1f);
            Thread.sleep(10);
        }
        for (var w = 0; w < cpu.length; w++) {
            var used = clocks.cpuTime(workers.threads()[w]) - cpu[w];
            assertThat(TimeUnit.NANOSECONDS.toMillis(used)).isLessThan(50);
        }
    }

    @Test
    void theFirstFailureIsRethrownTheOthersSuppressedAndNoSuccessorStarts() {
        var tick = scheduler(3);
        // Two failing roots, each with a successor that must never run, beside a root that runs.
        var graph = new SimulatedGraph(new int[] {1, 1, 1, 1, 1}, new int[][] {{0, 3}, {1, 4}});
        graph.failing[0] = true;
        graph.failing[1] = true;
        tick.prepare(graph.graph);
        for (var t = 0; t < 200; t++) {
            graph.clear();
            assertThatThrownBy(() -> tick.run(graph.graph, 1f))
                    .isInstanceOf(IllegalStateException.class)
                    .satisfies(failure -> {
                        var all = new ArrayList<String>();
                        all.add(failure.getMessage());
                        for (var suppressed : failure.getSuppressed()) {
                            all.add(suppressed.getMessage());
                        }
                        assertThat(all)
                                .isNotEmpty()
                                .doesNotHaveDuplicates()
                                .isSubsetOf("node 0 failed", "node 1 failed");
                    });
            assertThat(graph.completions.get(3)).isZero();
            assertThat(graph.completions.get(4)).isZero();
            assertThat(tick.joined()).isZero();
        }
        graph.failing[0] = false;
        graph.failing[1] = false;
        graph.clear();
        tick.run(graph.graph, 1f);
        graph.assertCompletedOnce();
    }

    @Test
    void aChunkThatThrowsFailsTheTickAndItsNodeIsAbandoned() {
        var tick = scheduler(3);
        var graph = new SimulatedGraph(new int[] {SimulatedGraph.CHUNKED, 1}, new int[][] {{0, 1}});
        graph.chunks[0] = 8;
        graph.failingChunk = 5;
        tick.prepare(graph.graph);
        assertThatThrownBy(() -> tick.run(graph.graph, 1f)).hasMessage("chunk 5 failed");
        assertThat(graph.abandoned.get(0)).isOne();
        assertThat(graph.completions.get(1)).isZero();
        graph.failingChunk = -1;
        graph.clear();
        tick.run(graph.graph, 1f);
        graph.assertCompletedOnce();
    }

    @Test
    void anErrorIsRethrownAsItIs() {
        var tick = scheduler(2);
        var graph = new SimulatedGraph(new int[] {1}, new int[0][]);
        graph.error = true;
        tick.prepare(graph.graph);
        assertThatThrownBy(() -> tick.run(graph.graph, 1f)).isInstanceOf(AssertionError.class);
    }

    @Test
    void workersWokenAtTheOpeningTakeTheNodesAKeylessRootReleases() {
        var tick = scheduler(7);
        tick.spins(0);
        // As in every real group: a keyless entry node, completed inline before the tick opens, releases the systems.
        var graph = new SimulatedGraph(
                new int[] {SimulatedGraph.KEYLESS, 1, 1, 1, 1}, new int[][] {{0, 1}, {0, 2}, {0, 3}, {0, 4}});
        graph.busyNanos = TimeUnit.MILLISECONDS.toNanos(20);
        tick.prepare(graph.graph);
        awaitParked();
        var before = tick.unparks();
        tick.run(graph.graph, 1f);
        graph.assertCompletedOnce();
        var participants = new HashSet<Integer>();
        for (var node = 1; node < 5; node++) {
            participants.add(graph.ranBy.get(node));
        }
        // Three workers woken once the tick is open take three of the four nodes while the thread that ticks runs one.
        assertThat(participants).hasSizeGreaterThan(1);
        assertThat(tick.unparks() - before).isBetween(3, 4);
    }

    @Test
    void aThrowableRecordedTwiceIsRethrownOnceAndLeavesNoFailureBehind() {
        var tick = scheduler(3);
        var graph = new SimulatedGraph(new int[] {1, 1, 1}, new int[0][]);
        graph.failing[0] = true;
        graph.failing[1] = true;
        graph.busyNanos = TimeUnit.MILLISECONDS.toNanos(2);
        var shared = new IllegalStateException("shared");
        graph.shared = shared;
        tick.prepare(graph.graph);
        for (var t = 0; t < 100; t++) {
            graph.clear();
            assertThatThrownBy(() -> tick.run(graph.graph, 1f)).isSameAs(shared);
            assertThat(shared.getSuppressed()).isEmpty();
            assertThat(tick.joined()).isZero();
        }
        graph.failing[0] = false;
        graph.failing[1] = false;
        graph.clear();
        tick.run(graph.graph, 1f);
        graph.assertCompletedOnce();
    }

    @Test
    void aWorkerWokenOutsideATickTouchesNoTickState() throws InterruptedException {
        var tick = new ParallelTick(3);
        var workers = Workers.start(tick, Thread.ofPlatform().daemon().factory(), worker -> {});
        started.add(workers);
        tick.spins(0);
        var graph = new SimulatedGraph(new int[] {1, 1, 1}, new int[0][]);
        tick.prepare(graph.graph);
        for (var round = 0; round < 200; round++) {
            tick.run(graph.graph, 1f);
            graph.clear();
            // Stray wakes between ticks: a worker sees no open tick, runs nothing and parks again.
            for (var thread : workers.threads()) {
                LockSupport.unpark(thread);
            }
            LockSupport.parkNanos(TimeUnit.MICROSECONDS.toNanos(100));
            for (var node = 0; node < 3; node++) {
                assertThat(graph.completions.get(node)).isZero();
                assertThat(graph.runs.get(node)).isZero();
            }
        }
        Thread.sleep(20);
        for (var thread : workers.threads()) {
            assertThat(thread.isAlive()).isTrue();
        }
        tick.run(graph.graph, 1f);
        graph.assertCompletedOnce();
    }

    @Test
    void aBuildFailingOnceTheWorkersRunStopsThem() throws InterruptedException {
        var tick = new ParallelTick(3);
        var workers = Workers.start(tick, Thread.ofPlatform().daemon().factory(), worker -> {});
        assertThatThrownBy(() -> workers.buildOrStop(() -> {
                    throw new IllegalStateException("build failed");
                }))
                .hasMessage("build failed");
        for (var thread : workers.threads()) {
            thread.join(TimeUnit.SECONDS.toMillis(5));
            assertThat(thread.isAlive()).isFalse();
        }
    }

    // Lets the workers reach their parked state between ticks.
    private static void awaitParked() {
        LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(20));
    }

    /// A graph of simulated nodes counting their completions.
    private static final class SimulatedGraph {
        static final int KEYLESS = 0;
        static final int PLAIN = 1;
        static final int INACTIVE = 2;
        static final int NOT_FIRING = 3;
        static final int CHUNKED = 4;

        private final TickGraph graph;
        private final int[] kinds;
        private final int[] chunks;
        private final boolean[] failing;
        private final AtomicIntegerArray completions;
        private final AtomicIntegerArray runs;
        private final AtomicIntegerArray chunkRuns;
        private final AtomicIntegerArray abandoned;
        // The participant that ran each plain node, plus one.
        private final AtomicIntegerArray ranBy;
        private volatile int failingChunk = -1;
        private volatile boolean error;
        // How long a plain or failing node runs, busy.
        private volatile long busyNanos;
        // The one instance failing nodes throw, when set.
        private volatile @Nullable RuntimeException shared;

        SimulatedGraph(Random random, int size) {
            this(randomKinds(random, size), randomEdges(random, size));
            for (var node = 0; node < size; node++) {
                if (kinds[node] == CHUNKED) {
                    chunks[node] = random.nextInt(4) == 0 ? 0 : 1 + random.nextInt(12);
                }
            }
        }

        SimulatedGraph(int[] kinds, int[][] edges) {
            this.kinds = kinds;
            var size = kinds.length;
            chunks = new int[size];
            failing = new boolean[size];
            completions = new AtomicIntegerArray(size);
            runs = new AtomicIntegerArray(size);
            chunkRuns = new AtomicIntegerArray(size * 16);
            abandoned = new AtomicIntegerArray(size);
            ranBy = new AtomicIntegerArray(size);
            var nodes = new TickNode[size];
            for (var node = 0; node < size; node++) {
                nodes[node] = kinds[node] == CHUNKED ? new Chunked(node) : new Plain(node);
            }
            var start = new int[size + 1];
            for (var edge : edges) {
                start[edge[0] + 1]++;
            }
            for (var node = 0; node < size; node++) {
                start[node + 1] += start[node];
            }
            var next = start.clone();
            var successors = new int[edges.length];
            for (var edge : edges) {
                successors[next[edge[0]]++] = edge[1];
            }
            graph = new TickGraph(nodes, start, successors, new boolean[size], null);
        }

        private static int[] randomKinds(Random random, int size) {
            var kinds = new int[size];
            for (var node = 0; node < size; node++) {
                kinds[node] = random.nextInt(KINDS);
            }
            return kinds;
        }

        private static int[][] randomEdges(Random random, int size) {
            var edges = new ArrayList<int[]>();
            for (var a = 0; a < size; a++) {
                for (var b = a + 1; b < size; b++) {
                    if (random.nextInt(4) == 0) {
                        edges.add(new int[] {a, b});
                    }
                }
            }
            return edges.toArray(int[][]::new);
        }

        void clear() {
            for (var node = 0; node < kinds.length; node++) {
                completions.set(node, 0);
                runs.set(node, 0);
                abandoned.set(node, 0);
                ranBy.set(node, 0);
            }
            for (var i = 0; i < chunkRuns.length(); i++) {
                chunkRuns.set(i, 0);
            }
        }

        void assertCompletedOnce() {
            for (var node = 0; node < kinds.length; node++) {
                assertThat(completions.get(node))
                        .as("completions of node %s", node)
                        .isOne();
                if (kinds[node] == PLAIN) {
                    assertThat(runs.get(node)).as("runs of node %s", node).isOne();
                }
                for (var chunk = 0; chunk < chunks[node]; chunk++) {
                    assertThat(chunkRuns.get(node * 16 + chunk))
                            .as("chunk %s of node %s", chunk, node)
                            .isOne();
                }
            }
        }

        // A plain node: runs, or does nothing when inactive or not firing; a keyless one completes inline.
        private final class Plain implements TickNode {
            private final int node;

            Plain(int node) {
                this.node = node;
            }

            @Override
            public int kind() {
                return kinds[node] == SimulatedGraph.KEYLESS ? KEYLESS : PLAIN;
            }

            @Override
            public void run(int participant, float delta) {
                if (error) {
                    throw new AssertionError("node " + node + " erred");
                }
                if (failing[node]) {
                    busy();
                    var failure = shared;
                    throw failure != null ? failure : new IllegalStateException("node " + node + " failed");
                }
                if (kinds[node] == SimulatedGraph.INACTIVE || kinds[node] == SimulatedGraph.NOT_FIRING) {
                    return;
                }
                if (kinds[node] == SimulatedGraph.PLAIN) {
                    runs.incrementAndGet(node);
                    ranBy.set(node, participant + 1);
                    busy();
                    Thread.onSpinWait();
                }
            }

            private void busy() {
                var end = System.nanoTime() + busyNanos;
                while (System.nanoTime() < end) {
                    Thread.onSpinWait();
                }
            }

            @Override
            public void completed(int participant) {
                completions.incrementAndGet(node);
            }
        }

        private final class Chunked extends ChunkedNode {
            private final int node;

            Chunked(int node) {
                this.node = node;
            }

            @Override
            int open(int participant, float delta) {
                return chunks[node];
            }

            @Override
            void runChunk(int participant, int chunk) {
                if (chunk == failingChunk) {
                    throw new IllegalStateException("chunk " + chunk + " failed");
                }
                chunkRuns.incrementAndGet(node * 16 + chunk);
            }

            @Override
            public void completed(int participant) {
                completions.incrementAndGet(node);
            }

            @Override
            void abandon() {
                abandoned.incrementAndGet(node);
            }
        }
    }
}
