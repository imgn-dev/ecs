package be.imgn.ecs.benchmarks.iteration;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.TableProbe;
import java.util.function.Consumer;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/// The baselines compute exactly what the generated systems compute, so their ratios compare equal work.
class IterationEquivalenceTest {

    private static final int ENTITIES = 100;
    private static final int TICKS = 3;

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void accessorBaselinesMatchTheSystem(boolean phased) {
        var accessor = after(phased, IterationBenchmark::accessor);

        assertThat(accessor).isNotEqualTo(after(phased, benchmark -> {}));
        assertThat(after(phased, IterationBenchmark::accessorBaseline)).isEqualTo(accessor);
        assertThat(after(phased, IterationBenchmark::idiomaticBaseline)).isEqualTo(accessor);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void fieldBaselineMatchesTheSystem(boolean phased) {
        var field = after(phased, IterationBenchmark::field);

        assertThat(field).isNotEqualTo(after(phased, benchmark -> {}));
        assertThat(after(phased, IterationBenchmark::fieldBaseline)).isEqualTo(field);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void thePhasedGroupRunsDragMoveAndBound(boolean phased) {
        var accessor = after(phased, IterationBenchmark::accessor);

        assertThat(accessor).isNotEqualTo(after(!phased, IterationBenchmark::accessor));
    }

    private static String after(boolean phased, Consumer<IterationBenchmark> method) {
        var benchmark = new IterationBenchmark();
        benchmark.setUp(ENTITIES, phased);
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
