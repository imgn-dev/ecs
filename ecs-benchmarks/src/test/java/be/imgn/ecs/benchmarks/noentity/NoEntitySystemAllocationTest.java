package be.imgn.ecs.benchmarks.noentity;

import static be.imgn.ecs.benchmarks.AllocationProbe.allocatedBytes;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NoEntitySystemAllocationTest {

    private final NoEntitySystemBenchmark benchmark = new NoEntitySystemBenchmark();

    @BeforeEach
    void setUp() {
        benchmark.setUp();
    }

    @AfterEach
    void tearDown() {
        benchmark.tearDown();
    }

    @Test
    void accessorAllocatesNothing() {
        assertThat(allocatedBytes(benchmark::accessor)).isZero();
    }
}
