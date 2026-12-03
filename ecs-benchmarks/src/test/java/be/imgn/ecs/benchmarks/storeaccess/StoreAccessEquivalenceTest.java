package be.imgn.ecs.benchmarks.storeaccess;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.TableProbe;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/// The baselines compute exactly what the generated systems compute, so their ratios compare equal work.
class StoreAccessEquivalenceTest {

    private static final int ENTITIES = 100;
    private static final int TICKS = 3;

    @Test
    void accessorBaselinesMatchTheSystem() {
        var accessor = after(StoreAccessBenchmark::accessor);

        assertThat(accessor).isNotEqualTo(after(benchmark -> {}));
        assertThat(after(StoreAccessBenchmark::accessorBaseline)).isEqualTo(accessor);
        assertThat(after(StoreAccessBenchmark::idiomaticBaseline)).isEqualTo(accessor);
    }

    @Test
    void fieldBaselineMatchesTheSystem() {
        var field = after(StoreAccessBenchmark::field);

        assertThat(field).isNotEqualTo(after(benchmark -> {}));
        assertThat(after(StoreAccessBenchmark::fieldBaseline)).isEqualTo(field);
    }

    private static String after(Consumer<StoreAccessBenchmark> method) {
        var benchmark = new StoreAccessBenchmark();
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
