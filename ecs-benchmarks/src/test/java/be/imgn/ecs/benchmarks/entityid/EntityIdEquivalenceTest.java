package be.imgn.ecs.benchmarks.entityid;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.TableProbe;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/// The baselines compute exactly what the generated systems compute, so their ratios compare equal work.
class EntityIdEquivalenceTest {

    private static final int ENTITIES = 100;
    private static final int TICKS = 3;

    @Test
    void accessorBaselinesMatchTheSystem() {
        var accessor = after(EntityIdBenchmark::accessor);

        assertThat(accessor).isNotEqualTo(after(benchmark -> {}));
        assertThat(after(EntityIdBenchmark::accessorBaseline)).isEqualTo(accessor);
        assertThat(after(EntityIdBenchmark::idiomaticBaseline)).isEqualTo(accessor);
    }

    @Test
    void fieldBaselineMatchesTheSystem() {
        var field = after(EntityIdBenchmark::field);

        assertThat(field).isNotEqualTo(after(benchmark -> {}));
        assertThat(after(EntityIdBenchmark::fieldBaseline)).isEqualTo(field);
    }

    private static String after(Consumer<EntityIdBenchmark> method) {
        var benchmark = new EntityIdBenchmark();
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
