package be.imgn.ecs.benchmarks.fieldkinds;

import static be.imgn.ecs.benchmarks.AllocationProbe.ENTITIES;
import static be.imgn.ecs.benchmarks.AllocationProbe.allocatedBytes;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class FieldKindsAllocationTest {

    private final FieldKindsBenchmark benchmark = new FieldKindsBenchmark();

    @AfterEach
    void tearDown() {
        benchmark.tearDown();
    }

    @ParameterizedTest
    @EnumSource(Workload.class)
    void accessorAllocatesNothing(Workload workload) {
        benchmark.setUp(workload, ENTITIES);

        assertThat(allocatedBytes(benchmark::accessor)).isZero();
    }

    @ParameterizedTest
    @EnumSource(Workload.class)
    void fieldAllocatesNothing(Workload workload) {
        benchmark.setUp(workload, ENTITIES);

        assertThat(allocatedBytes(benchmark::field)).isZero();
    }
}
