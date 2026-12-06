package be.imgn.ecs.benchmarks.query;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.function.Consumer;
import java.util.function.ToIntFunction;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/// The baselines count exactly the near pairs the generated systems count, so their ratios compare equal work.
class QueryEquivalenceTest {

    private static final int ENTITIES = 200;
    private static final int TICKS = 3;

    @ParameterizedTest
    @EnumSource(Pattern.class)
    void baselinesCountWhatTheSystemsCount(Pattern pattern) {
        var accessor = after(pattern, QueryBenchmark::accessor, QueryBenchmark::accessorNear);

        assertThat(accessor).isPositive();
        assertThat(after(pattern, QueryBenchmark::accessorBaseline, QueryBenchmark::accessorBaselineNear))
                .isEqualTo(accessor);
        assertThat(after(pattern, QueryBenchmark::field, QueryBenchmark::fieldNear))
                .isEqualTo(accessor);
        assertThat(after(pattern, QueryBenchmark::fieldBaseline, QueryBenchmark::fieldBaselineNear))
                .isEqualTo(accessor);
        assertThat(after(pattern, QueryBenchmark::idiomaticBaseline, QueryBenchmark::idiomaticBaselineNear))
                .isEqualTo(accessor);
    }

    @ParameterizedTest
    @EnumSource(Pattern.class)
    void theScanReadsEveryBodyOncePerBody(Pattern pattern) {
        // Each body is near itself, so the count is at least the number of bodies per run.
        assertThat(after(pattern, QueryBenchmark::accessor, QueryBenchmark::accessorNear))
                .isGreaterThanOrEqualTo(TICKS * ENTITIES);
    }

    private static int after(Pattern pattern, Consumer<QueryBenchmark> method, ToIntFunction<QueryBenchmark> near) {
        var benchmark = new QueryBenchmark();
        benchmark.setUp(pattern, ENTITIES);
        try {
            for (var tick = 0; tick < TICKS; tick++) {
                method.accept(benchmark);
            }
            return near.applyAsInt(benchmark);
        } finally {
            benchmark.tearDown();
        }
    }
}
