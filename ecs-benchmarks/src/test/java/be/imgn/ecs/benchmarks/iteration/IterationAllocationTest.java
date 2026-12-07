package be.imgn.ecs.benchmarks.iteration;

import static be.imgn.ecs.benchmarks.AllocationProbe.ENTITIES;
import static be.imgn.ecs.benchmarks.AllocationProbe.allocatedBytes;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class IterationAllocationTest {

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void accessorAllocatesNothing(boolean phased) {
        var benchmark = new IterationBenchmark();
        benchmark.setUp(ENTITIES, phased);
        try {
            assertThat(allocatedBytes(benchmark::accessor)).isZero();
        } finally {
            benchmark.tearDown();
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void fieldAllocatesNothing(boolean phased) {
        var benchmark = new IterationBenchmark();
        benchmark.setUp(ENTITIES, phased);
        try {
            assertThat(allocatedBytes(benchmark::field)).isZero();
        } finally {
            benchmark.tearDown();
        }
    }
}
