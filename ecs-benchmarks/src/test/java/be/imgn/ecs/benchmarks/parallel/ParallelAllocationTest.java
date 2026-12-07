package be.imgn.ecs.benchmarks.parallel;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.AllocationProbe;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/// Every parallel benchmark method allocates nothing in steady state, on the benchmark thread and on every worker
/// and crew thread, counted exactly per thread.
class ParallelAllocationTest {

    private static final int ENTITIES = 4_096;
    private static final int PARTICIPANTS = 3;
    private static final int WARM_UP = 5_000;
    private static final int MEASURED = 1_000;

    @Test
    void heavyAllocatesNothing() {
        var benchmark = new ParallelHeavyBenchmark();
        benchmark.setUp(ENTITIES, PARTICIPANTS);
        try {
            assertNothingAllocated(
                    benchmark.rig(),
                    List.of(
                            benchmark::accessor,
                            benchmark::accessorBaseline,
                            benchmark::field,
                            benchmark::fieldBaseline,
                            benchmark::idiomaticBaseline));
        } finally {
            benchmark.tearDown();
        }
    }

    @Test
    void lightAllocatesNothing() {
        var benchmark = new ParallelLightBenchmark();
        benchmark.setUp(ENTITIES, PARTICIPANTS);
        try {
            assertNothingAllocated(
                    benchmark.rig(),
                    List.of(
                            benchmark::accessor,
                            benchmark::accessorBaseline,
                            benchmark::field,
                            benchmark::fieldBaseline,
                            benchmark::idiomaticBaseline));
        } finally {
            benchmark.tearDown();
        }
    }

    @Test
    void systemsAndChainsAllocateNothing() {
        var independent = new IndependentSystemsBenchmark();
        independent.setUp(ENTITIES, PARTICIPANTS);
        var chains = new ChainsBenchmark();
        chains.setUp(ENTITIES, PARTICIPANTS);
        var light = new LightLoads();
        light.setUp(ENTITIES, PARTICIPANTS);
        try {
            assertNothingAllocated(
                    independent.rig(),
                    List.of(independent::accessor, independent::accessorBaseline, independent::idiomaticBaseline));
            assertNothingAllocated(
                    chains.rig(), List.of(chains::accessor, chains::accessorBaseline, chains::idiomaticBaseline));
            assertNothingAllocated(
                    light.rig(), List.of(light::accessor, light::accessorBaseline, light::field, light::fieldBaseline));
        } finally {
            independent.tearDown();
            chains.tearDown();
            light.close();
        }
    }

    @Test
    void coordinationAndSmallGroupAllocateNothing() {
        var coordination = new CoordinationBenchmark();
        coordination.setUp(PARTICIPANTS);
        var small = new SmallGroupBenchmark();
        small.setUp(ENTITIES, PARTICIPANTS);
        try {
            assertNothingAllocated(coordination.rig(), List.of(coordination::backToBack));
            assertNothingAllocated(small.rig(), List.of(small::tick));
        } finally {
            coordination.tearDown();
            small.tearDown();
        }
    }

    private static void assertNothingAllocated(Rig rig, List<Runnable> operations) {
        var threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        assertThat(threads.isThreadAllocatedMemorySupported()).isTrue();
        assertThat(threads.isThreadAllocatedMemoryEnabled()).isTrue();
        var participants = new ArrayList<Thread>(rig.threads());
        participants.add(Thread.currentThread());
        assertThat(participants).hasSizeGreaterThanOrEqualTo(2 * PARTICIPANTS - 1);
        var ids = participants.stream().mapToLong(Thread::threadId).toArray();
        // What a reading allocates on the calling thread, its result array, measured by two readings in a row.
        var first = threads.getThreadAllocatedBytes(ids);
        var second = threads.getThreadAllocatedBytes(ids);
        var reading = new long[ids.length];
        for (var i = 0; i < ids.length; i++) {
            reading[i] = second[i] - first[i];
        }
        for (var operation : operations) {
            for (var i = 0; i < WARM_UP; i++) {
                operation.run();
            }
            // The smallest count of each thread over up to ATTEMPTS windows, as AllocationProbe measures one thread.
            var smallest = new long[ids.length];
            Arrays.fill(smallest, Long.MAX_VALUE);
            var allocating = true;
            for (var attempt = 0; attempt < AllocationProbe.ATTEMPTS && allocating; attempt++) {
                var before = threads.getThreadAllocatedBytes(ids);
                for (var i = 0; i < MEASURED; i++) {
                    operation.run();
                }
                var after = threads.getThreadAllocatedBytes(ids);
                allocating = false;
                for (var i = 0; i < ids.length; i++) {
                    smallest[i] = Math.min(smallest[i], after[i] - before[i] - reading[i]);
                    allocating |= smallest[i] != 0;
                }
            }
            for (var i = 0; i < participants.size(); i++) {
                assertThat(smallest[i])
                        .as("bytes allocated by %s", participants.get(i).getName())
                        .isZero();
            }
        }
    }
}
