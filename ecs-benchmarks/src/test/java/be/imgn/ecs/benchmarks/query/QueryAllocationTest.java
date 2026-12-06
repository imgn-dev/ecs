package be.imgn.ecs.benchmarks.query;

import static be.imgn.ecs.benchmarks.AllocationProbe.allocatedBytes;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class QueryAllocationTest {

    // Fewer than the probe's usual entities: each tick reads every body once per body.
    private static final int ENTITIES = 100;

    private final QueryBenchmark benchmark = new QueryBenchmark();

    @AfterEach
    void tearDown() {
        benchmark.tearDown();
    }

    @ParameterizedTest
    @EnumSource(Pattern.class)
    void accessorAllocatesNothing(Pattern pattern) {
        benchmark.setUp(pattern, ENTITIES);

        assertThat(allocatedBytes(benchmark::accessor)).isZero();
    }

    @ParameterizedTest
    @EnumSource(Pattern.class)
    void fieldAllocatesNothing(Pattern pattern) {
        benchmark.setUp(pattern, ENTITIES);

        assertThat(allocatedBytes(benchmark::field)).isZero();
    }
}
