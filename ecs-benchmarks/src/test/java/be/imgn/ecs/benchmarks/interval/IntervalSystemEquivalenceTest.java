package be.imgn.ecs.benchmarks.interval;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.TableProbe;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/// The baselines compute exactly what the generated systems compute, so their ratios compare equal work.
class IntervalSystemEquivalenceTest {

    private static final int ENTITIES = 100;
    private static final int TICKS = 5;

    @Test
    void accessorBaselinesMatchTheSystem() {
        var accessor = after(IntervalSystemBenchmark::accessor);

        assertThat(accessor).isNotEqualTo(after(benchmark -> {}));
        assertThat(after(IntervalSystemBenchmark::accessorBaseline)).isEqualTo(accessor);
        assertThat(after(IntervalSystemBenchmark::idiomaticBaseline)).isEqualTo(accessor);
    }

    @Test
    void fieldBaselineMatchesTheSystem() {
        var field = after(IntervalSystemBenchmark::field);

        assertThat(field).isNotEqualTo(after(benchmark -> {}));
        assertThat(after(IntervalSystemBenchmark::fieldBaseline)).isEqualTo(field);
    }

    private static String after(Consumer<IntervalSystemBenchmark> method) {
        var benchmark = new IntervalSystemBenchmark();
        benchmark.setUp(ENTITIES);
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
