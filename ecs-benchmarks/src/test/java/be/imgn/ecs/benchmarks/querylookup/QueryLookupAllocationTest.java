package be.imgn.ecs.benchmarks.querylookup;

import static be.imgn.ecs.benchmarks.AllocationProbe.ENTITIES;
import static be.imgn.ecs.benchmarks.AllocationProbe.allocatedBytes;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class QueryLookupAllocationTest {

    private final QueryLookupBenchmark benchmark = new QueryLookupBenchmark();

    @AfterEach
    void tearDown() {
        benchmark.tearDown();
    }

    @ParameterizedTest
    @EnumSource(Operation.class)
    void parameterAllocatesNothing(Operation operation) {
        benchmark.setUp(operation, Setting.PARAMETER, ENTITIES);

        assertThat(allocatedBytes(benchmark::accessor)).isZero();
    }

    @ParameterizedTest
    @EnumSource(Operation.class)
    void worldAllocatesNothing(Operation operation) {
        benchmark.setUp(operation, Setting.WORLD, ENTITIES);

        assertThat(allocatedBytes(benchmark::accessor)).isZero();
    }
}
