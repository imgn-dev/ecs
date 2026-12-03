package be.imgn.ecs.benchmarks.fragmentation;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.TableProbe;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/// The baselines compute exactly what the generated systems compute, so their ratios compare equal work.
class FragmentationEquivalenceTest {

    private static final int ENTITIES = 200;
    private static final int TICKS = 3;

    @Test
    void accessorBaselinesMatchTheSystem() {
        var accessor = after(FragmentationBenchmark::accessor);

        assertThat(accessor).isNotEqualTo(after(benchmark -> {}));
        assertThat(after(FragmentationBenchmark::accessorBaseline)).isEqualTo(accessor);
        assertThat(after(FragmentationBenchmark::idiomaticBaseline)).isEqualTo(accessor);
    }

    @Test
    void fieldBaselineMatchesTheSystem() {
        var field = after(FragmentationBenchmark::field);

        assertThat(field).isNotEqualTo(after(benchmark -> {}));
        assertThat(after(FragmentationBenchmark::fieldBaseline)).isEqualTo(field);
    }

    private static String after(Consumer<FragmentationBenchmark> method) {
        var benchmark = new FragmentationBenchmark();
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
