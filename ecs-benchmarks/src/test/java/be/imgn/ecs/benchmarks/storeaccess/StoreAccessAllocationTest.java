package be.imgn.ecs.benchmarks.storeaccess;

import static be.imgn.ecs.benchmarks.AllocationProbe.ENTITIES;
import static be.imgn.ecs.benchmarks.AllocationProbe.allocatedBytes;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class StoreAccessAllocationTest {

    private final StoreAccessBenchmark benchmark = new StoreAccessBenchmark();

    @BeforeEach
    void setUp() {
        benchmark.setUp(ENTITIES);
    }

    @AfterEach
    void tearDown() {
        benchmark.tearDown();
    }

    @Test
    void accessorAllocatesNothing() {
        assertThat(allocatedBytes(benchmark::accessor)).isZero();
    }

    @Test
    void fieldAllocatesNothing() {
        assertThat(allocatedBytes(benchmark::field)).isZero();
    }
}
