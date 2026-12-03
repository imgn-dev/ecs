package be.imgn.ecs.benchmarks.churn;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.TableProbe;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/// Both methods make exactly the same changes, so their ratio compares equal work.
class WorldChurnEquivalenceTest {

    private static final int ENTITIES = 100;
    // More than the entity count, so every initial entity is replaced.
    private static final int OPERATIONS = 250;

    @Test
    void typedMakesTheGenericChanges() {
        var generic = after(WorldChurnBenchmark::generic);

        assertThat(generic).isNotEqualTo(after(benchmark -> {}));
        assertThat(after(WorldChurnBenchmark::typed)).isEqualTo(generic);
    }

    private static String after(Consumer<WorldChurnBenchmark> method) {
        var benchmark = new WorldChurnBenchmark();
        benchmark.setUp(ENTITIES);
        try {
            for (var operation = 0; operation < OPERATIONS; operation++) {
                method.accept(benchmark);
            }
            return TableProbe.snapshot();
        } finally {
            benchmark.tearDown();
        }
    }
}
