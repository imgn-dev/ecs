package be.imgn.ecs.benchmarks.aspectfilter;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.TableProbe;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/// The baselines compute exactly what the generated systems compute, so their ratios compare equal work.
class AspectFilterEquivalenceTest {

    private static final int ENTITIES = 200;
    private static final int TICKS = 3;

    @Test
    void accessorBaselinesMatchTheSystem() {
        var accessor = after(AspectFilterBenchmark::accessor);

        assertThat(accessor).isNotEqualTo(after(benchmark -> {}));
        assertThat(after(AspectFilterBenchmark::accessorBaseline)).isEqualTo(accessor);
        assertThat(after(AspectFilterBenchmark::idiomaticBaseline)).isEqualTo(accessor);
    }

    @Test
    void fieldBaselineMatchesTheSystem() {
        var field = after(AspectFilterBenchmark::field);

        assertThat(field).isNotEqualTo(after(benchmark -> {}));
        assertThat(after(AspectFilterBenchmark::fieldBaseline)).isEqualTo(field);
    }

    private static String after(Consumer<AspectFilterBenchmark> method) {
        var benchmark = new AspectFilterBenchmark();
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
