package be.imgn.ecs.benchmarks.querylookup;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.function.Consumer;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/// The baselines compute exactly what the library computes, so their ratios compare equal work.
class QueryLookupEquivalenceTest {

    private static final int ENTITIES = 1_000;
    private static final int RUNS = 3;

    @ParameterizedTest
    @CsvSource({"COUNT, PARAMETER", "COUNT, WORLD", "CONTAINS, PARAMETER", "CONTAINS, WORLD"})
    void baselinesComputeWhatTheLibraryComputes(Operation operation, Setting setting) {
        var library = after(operation, setting, QueryLookupBenchmark::accessor);

        assertThat(library).isPositive();
        assertThat(after(operation, setting, QueryLookupBenchmark::accessorBaseline))
                .isEqualTo(library);
        assertThat(after(operation, setting, QueryLookupBenchmark::idiomaticBaseline))
                .isEqualTo(library);
    }

    private static long after(Operation operation, Setting setting, Consumer<QueryLookupBenchmark> method) {
        var benchmark = new QueryLookupBenchmark();
        benchmark.setUp(operation, setting, ENTITIES);
        try {
            for (var run = 0; run < RUNS; run++) {
                method.accept(benchmark);
            }
            return benchmark.total();
        } finally {
            benchmark.tearDown();
        }
    }
}
