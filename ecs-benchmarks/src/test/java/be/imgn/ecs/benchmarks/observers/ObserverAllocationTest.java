package be.imgn.ecs.benchmarks.observers;

import static be.imgn.ecs.benchmarks.AllocationProbe.ENTITIES;
import static be.imgn.ecs.benchmarks.AllocationProbe.allocatedBytes;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ObserverAllocationTest {

    @ParameterizedTest
    @EnumSource(Case.class)
    void everyCaseAllocatesNothing(Case workload) {
        var benchmark = new ObserverBenchmark();
        benchmark.setUp(workload, ENTITIES);
        try {
            assertThat(allocatedBytes(benchmark::accessor)).isZero();
            assertThat(allocatedBytes(benchmark::field)).isZero();
        } finally {
            benchmark.tearDown();
        }
    }
}
