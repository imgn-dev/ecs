package be.imgn.ecs.benchmarks.changes;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.TableProbe;
import java.util.function.Consumer;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/// The baselines compute exactly what the generated systems compute, so their ratios compare equal work: the same
/// columns after the writers, the same sum after the readers.
class ChangeDetectionEquivalenceTest {

    private static final int DIVISOR = 1_000;
    private static final int TICKS = 3;

    @ParameterizedTest
    @EnumSource(value = Case.class, names = "CHANGED_NONE", mode = EnumSource.Mode.EXCLUDE)
    void baselinesMatchTheSystems(Case workload) {
        var accessor = after(workload, ChangeDetectionBenchmark::accessor);
        var field = after(workload, ChangeDetectionBenchmark::field);

        assertThat(accessor).isNotEqualTo(after(workload, benchmark -> {}));
        assertThat(after(workload, ChangeDetectionBenchmark::accessorBaseline)).isEqualTo(accessor);
        assertThat(after(workload, ChangeDetectionBenchmark::fieldBaseline)).isEqualTo(field);
        if (workload != Case.STORE_WRITE_TRACKED) {
            assertThat(after(workload, ChangeDetectionBenchmark::idiomaticBaseline))
                    .isEqualTo(accessor);
        }
    }

    @ParameterizedTest
    @EnumSource(value = Case.class, names = "CHANGED_NONE")
    void withNothingChangedTheFilteredReaderReadsNothingAfterItsFirstRun(Case workload) {
        var benchmark = new ChangeDetectionBenchmark();
        benchmark.setUp(workload, DIVISOR);
        try {
            benchmark.accessor();
            var first = benchmark.sum();
            benchmark.accessor();
            benchmark.field();
            var filtered = benchmark.sum();
            benchmark.accessorBaseline();

            assertThat(first).isPositive();
            assertThat(benchmark.sum()).isEqualTo(filtered + first);
        } finally {
            benchmark.tearDown();
        }
    }

    private static String after(Case workload, Consumer<ChangeDetectionBenchmark> method) {
        var benchmark = new ChangeDetectionBenchmark();
        benchmark.setUp(workload, DIVISOR);
        try {
            for (var tick = 0; tick < TICKS; tick++) {
                method.accept(benchmark);
            }
            return TableProbe.snapshot() + "sum " + benchmark.sum();
        } finally {
            benchmark.tearDown();
        }
    }
}
