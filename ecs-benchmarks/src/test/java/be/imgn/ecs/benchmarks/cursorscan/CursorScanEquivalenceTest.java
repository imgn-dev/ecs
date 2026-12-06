package be.imgn.ecs.benchmarks.cursorscan;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/// The baselines read the same values and make exactly the moves the library makes, entity handles and row order
/// included, so their ratios compare equal work.
class CursorScanEquivalenceTest {

    private static final int ENTITIES = 1_000;
    // More than the selection's period, so the selection wraps and entities are toggled back.
    private static final int OPERATIONS = 250;

    @Test
    void baselinesMakeTheLibrarysMoves() {
        var benchmark = new CursorScanBenchmark();
        benchmark.setUp(ENTITIES);
        try {
            var before = benchmark.accessorRows();
            for (var operation = 0; operation < OPERATIONS; operation++) {
                benchmark.accessor();
                benchmark.accessorBaseline();
                benchmark.field();
                benchmark.fieldBaseline();
                benchmark.idiomaticBaseline();
            }

            var accessor = benchmark.accessorRows();
            assertThat(accessor).hasSize(ENTITIES).isNotEqualTo(before).anyMatch(row -> row.contains("frozen"));
            var baselines = benchmark.baselineRows();
            assertThat(baselines.get(0)).isEqualTo(accessor);
            assertThat(baselines.get(1)).isEqualTo(benchmark.fieldRows());
            assertThat(baselines.get(2)).isEqualTo(accessor);
            assertThat(benchmark.sums()).containsOnly(benchmark.sums().getFirst());
        } finally {
            benchmark.tearDown();
        }
    }
}
