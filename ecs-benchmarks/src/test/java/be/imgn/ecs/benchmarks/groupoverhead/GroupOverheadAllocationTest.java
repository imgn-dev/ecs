package be.imgn.ecs.benchmarks.groupoverhead;

import static be.imgn.ecs.benchmarks.AllocationProbe.allocatedBytes;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class GroupOverheadAllocationTest {

    /// The workload's own count, smaller than the allocation tests' usual 1,000.
    private static final int ENTITIES = 100;

    private final GroupOverheadBenchmark benchmark = new GroupOverheadBenchmark();

    @AfterEach
    void tearDown() {
        benchmark.tearDown();
    }

    @Test
    void accessorAllocatesNothing() {
        benchmark.setUp(ENTITIES);

        assertThat(allocatedBytes(benchmark::accessor)).isZero();
    }
}
