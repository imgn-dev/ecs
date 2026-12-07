package be.imgn.ecs.benchmarks.phased;

import static be.imgn.ecs.benchmarks.AllocationProbe.ENTITIES;
import static be.imgn.ecs.benchmarks.AllocationProbe.allocatedBytes;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PhasedGroupAllocationTest {

    private final PhasedGroupBenchmark benchmark = new PhasedGroupBenchmark();

    @BeforeEach
    void setUp() {
        benchmark.setUp(ENTITIES);
    }

    @AfterEach
    void tearDown() {
        benchmark.tearDown();
    }

    @Test
    void libraryAllocatesNothing() {
        assertThat(allocatedBytes(benchmark::library)).isZero();
    }
}
