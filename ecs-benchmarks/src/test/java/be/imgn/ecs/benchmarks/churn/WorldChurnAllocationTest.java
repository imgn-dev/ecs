package be.imgn.ecs.benchmarks.churn;

import static be.imgn.ecs.benchmarks.AllocationProbe.ENTITIES;
import static be.imgn.ecs.benchmarks.AllocationProbe.allocatedBytes;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class WorldChurnAllocationTest {

    private final WorldChurnBenchmark benchmark = new WorldChurnBenchmark();

    @AfterEach
    void tearDown() {
        benchmark.tearDown();
    }

    @Test
    void genericAllocatesNothing() {
        benchmark.setUp(ENTITIES);

        assertThat(allocatedBytes(benchmark::generic)).isZero();
    }
}
