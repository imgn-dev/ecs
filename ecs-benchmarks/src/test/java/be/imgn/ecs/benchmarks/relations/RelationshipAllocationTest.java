package be.imgn.ecs.benchmarks.relations;

import static be.imgn.ecs.benchmarks.AllocationProbe.allocatedBytes;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class RelationshipAllocationTest {

    private static final int DIVISOR = 100;

    @ParameterizedTest
    @EnumSource(Case.class)
    void everyCaseAllocatesNothing(Case workload) {
        var benchmark = new RelationshipBenchmark();
        benchmark.setUp(workload, workload.entities() >= 1_000_000 ? DIVISOR * 10 : DIVISOR);
        try {
            assertThat(allocatedBytes(benchmark::accessor)).isZero();
            assertThat(allocatedBytes(benchmark::field)).isZero();
        } finally {
            benchmark.tearDown();
        }
    }
}
