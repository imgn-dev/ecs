package be.imgn.ecs.benchmarks.observers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.function.Consumer;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/// The baselines make the same calls with the same values as the engine's observers: the same entities destroyed,
/// with the same positions, and as many created; `born` called as often.
class ObserverEquivalenceTest {

    private static final int ENTITIES = 1_000;
    private static final int TICKS = 3;

    @ParameterizedTest
    @EnumSource(
            value = Case.class,
            names = {"CHURN_OBSERVED", "CASCADE", "BETWEEN_TICKS"})
    void baselinesMakeTheSameCalls(Case workload) {
        var accessor = after(workload, ObserverBenchmark::accessor);
        var field = after(workload, ObserverBenchmark::field);

        assertThat(after(workload, ObserverBenchmark::accessorBaseline)).isEqualTo(accessor);
        assertThat(after(workload, ObserverBenchmark::fieldBaseline)).isEqualTo(field);
        var idiomatic = after(workload, ObserverBenchmark::idiomaticBaseline);
        assertThat(idiomatic[0]).isCloseTo(accessor[0], within(1e-6 * Math.abs(accessor[0])));
        assertThat(idiomatic[1]).isEqualTo(accessor[1]);
        assertThat(workload == Case.BETWEEN_TICKS ? accessor[1] : accessor[0]).isPositive();
    }

    @ParameterizedTest
    @EnumSource(value = Case.class, names = "CHURN_UNOBSERVED")
    void theUnobservedChurnRunsInBothEngines(Case workload) {
        var benchmark = new ObserverBenchmark();
        benchmark.setUp(workload, ENTITIES);
        try {
            var bornInSetUp = benchmark.born();
            for (var tick = 0; tick < TICKS; tick++) {
                benchmark.accessor();
                benchmark.accessorBaseline();
                benchmark.field();
                benchmark.fieldBaseline();
            }
            assertThat(benchmark.sum()).isZero();
            assertThat(benchmark.born()).isEqualTo(bornInSetUp);
        } finally {
            benchmark.tearDown();
        }
    }

    private static double[] after(Case workload, Consumer<ObserverBenchmark> method) {
        var benchmark = new ObserverBenchmark();
        benchmark.setUp(workload, ENTITIES);
        try {
            for (var tick = 0; tick < TICKS; tick++) {
                method.accept(benchmark);
            }
            return new double[] {benchmark.sum(), benchmark.born()};
        } finally {
            benchmark.tearDown();
        }
    }
}
