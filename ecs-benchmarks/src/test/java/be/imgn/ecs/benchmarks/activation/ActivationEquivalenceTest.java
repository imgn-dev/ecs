package be.imgn.ecs.benchmarks.activation;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.TableProbe;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/// The baselines compute exactly what the generated systems compute, so their ratios compare equal work.
class ActivationEquivalenceTest {

    private static final int ENTITIES = 100;
    private static final int TICKS = 3;

    @Test
    void activationBaselinesMatchTheGroups() {
        for (var inactive : new int[] {0, 16, 32}) {
            var accessor = activation(inactive, ActivationBenchmark::accessor);
            var field = activation(inactive, ActivationBenchmark::field);

            assertThat(activation(inactive, ActivationBenchmark::accessorBaseline))
                    .isEqualTo(accessor);
            assertThat(activation(inactive, ActivationBenchmark::idiomaticBaseline))
                    .isEqualTo(accessor);
            assertThat(activation(inactive, ActivationBenchmark::fieldBaseline)).isEqualTo(field);
            assertThat(accessor.equals(activation(inactive, benchmark -> {}))).isEqualTo(inactive == 32);
        }
    }

    @Test
    void systemTickBaselinesMatchTheOwnTicks() {
        for (var standalone : new boolean[] {true, false}) {
            var accessor = tick(standalone, SystemTickBenchmark::accessor);
            var field = tick(standalone, SystemTickBenchmark::field);

            assertThat(accessor).isNotEqualTo(tick(standalone, benchmark -> {}));
            assertThat(tick(standalone, SystemTickBenchmark::accessorBaseline)).isEqualTo(accessor);
            assertThat(tick(standalone, SystemTickBenchmark::idiomaticBaseline)).isEqualTo(accessor);
            assertThat(tick(standalone, SystemTickBenchmark::fieldBaseline)).isEqualTo(field);
        }
    }

    private static String activation(int inactive, Consumer<ActivationBenchmark> method) {
        var benchmark = new ActivationBenchmark();
        benchmark.setUp(ENTITIES, inactive);
        try {
            for (var tick = 0; tick < TICKS; tick++) {
                method.accept(benchmark);
            }
            return TableProbe.snapshot();
        } finally {
            benchmark.tearDown();
        }
    }

    private static String tick(boolean standalone, Consumer<SystemTickBenchmark> method) {
        var benchmark = new SystemTickBenchmark();
        benchmark.setUp(ENTITIES, standalone);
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
