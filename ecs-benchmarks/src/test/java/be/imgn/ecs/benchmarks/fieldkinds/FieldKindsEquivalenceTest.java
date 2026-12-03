package be.imgn.ecs.benchmarks.fieldkinds;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.TableProbe;
import java.util.function.Consumer;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/// The baselines compute exactly what the generated systems compute, so their ratios compare equal work.
class FieldKindsEquivalenceTest {

    private static final int ENTITIES = 100;
    private static final int TICKS = 3;

    @ParameterizedTest
    @EnumSource(Workload.class)
    void accessorBaselinesMatchTheSystem(Workload workload) {
        var accessor = after(workload, FieldKindsBenchmark::accessor);

        assertThat(accessor).isNotEqualTo(after(workload, benchmark -> {}));
        assertThat(after(workload, FieldKindsBenchmark::accessorBaseline)).isEqualTo(accessor);
        assertThat(after(workload, FieldKindsBenchmark::idiomaticBaseline)).isEqualTo(accessor);
    }

    @ParameterizedTest
    @EnumSource(Workload.class)
    void fieldBaselineMatchesTheSystem(Workload workload) {
        var field = after(workload, FieldKindsBenchmark::field);

        assertThat(field).isNotEqualTo(after(workload, benchmark -> {}));
        assertThat(after(workload, FieldKindsBenchmark::fieldBaseline)).isEqualTo(field);
    }

    private static String after(Workload workload, Consumer<FieldKindsBenchmark> method) {
        var benchmark = new FieldKindsBenchmark();
        benchmark.setUp(workload, ENTITIES);
        try {
            for (var tick = 0; tick < TICKS; tick++) {
                method.accept(benchmark);
            }
            return TableProbe.snapshot();
        } finally {
            benchmark.tearDown();
        }
    }
}
