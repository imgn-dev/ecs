package be.imgn.ecs.benchmarks.values;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.TableProbe;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/// The baselines compute exactly what the generated systems compute, so their ratios compare equal work.
class ValuesEquivalenceTest {

    private static final int ENTITIES = 100;
    private static final int TICKS = 3;

    @Test
    void providedValueBaselinesMatchTheGroups() {
        var accessor = alpha(ProvidedValueBenchmark::accessor);
        var field = alpha(ProvidedValueBenchmark::field);

        assertThat(accessor).isNotEqualTo(alpha(benchmark -> {}));
        assertThat(alpha(ProvidedValueBenchmark::accessorBaseline)).isEqualTo(accessor);
        assertThat(alpha(ProvidedValueBenchmark::idiomaticBaseline)).isEqualTo(accessor);
        assertThat(alpha(ProvidedValueBenchmark::fieldBaseline)).isEqualTo(field);
    }

    @Test
    void objectValueBaselinesMatchTheGroups() {
        for (var nullable : new boolean[] {false, true}) {
            var accessor = camera(nullable, ObjectValueBenchmark::accessor);
            var field = camera(nullable, ObjectValueBenchmark::field);

            assertThat(accessor).isNotEqualTo(camera(nullable, benchmark -> {}));
            assertThat(camera(nullable, ObjectValueBenchmark::accessorBaseline)).isEqualTo(accessor);
            assertThat(camera(nullable, ObjectValueBenchmark::idiomaticBaseline))
                    .isEqualTo(accessor);
            assertThat(camera(nullable, ObjectValueBenchmark::fieldBaseline)).isEqualTo(field);
            assertThat(camera(nullable, ObjectValueBenchmark::accessorHostField))
                    .isEqualTo(accessor);
        }
    }

    @Test
    void providerDispatchBaselineMakesTheSameCalls() {
        assertThat(dispatch(ProviderDispatchBenchmark::accessorBaseline))
                .isEqualTo(dispatch(ProviderDispatchBenchmark::accessor))
                .isPositive();
    }

    private static String alpha(Consumer<ProvidedValueBenchmark> method) {
        var benchmark = new ProvidedValueBenchmark();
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

    private static String camera(boolean nullable, Consumer<ObjectValueBenchmark> method) {
        var benchmark = new ObjectValueBenchmark();
        benchmark.setUp(ENTITIES, nullable);
        try {
            for (var tick = 0; tick < TICKS; tick++) {
                method.accept(benchmark);
            }
            return TableProbe.snapshot();
        } finally {
            benchmark.tearDown();
        }
    }

    private static long dispatch(Consumer<ProviderDispatchBenchmark> method) {
        var benchmark = new ProviderDispatchBenchmark();
        benchmark.setUp();
        try {
            for (var tick = 0; tick < TICKS; tick++) {
                method.accept(benchmark);
            }
            return benchmark.sum();
        } finally {
            benchmark.tearDown();
        }
    }
}
