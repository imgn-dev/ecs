package be.imgn.ecs.benchmarks.composition;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Engine;
import java.io.IOException;
import org.junit.jupiter.api.Test;

/// The composition benchmark builds its engine from its 100 hosts, all of them or the filtered part.
class CompositionBenchmarkTest {

    private static final int HOSTS = 100;

    @Test
    void theFiltersKeepPartOfTheHosts() throws IOException, ClassNotFoundException {
        try (var all = CompositionBenchmark.injector(false);
                var filtered = CompositionBenchmark.injector(true)) {
            assertThat(kept(all.getInstance(Engine.class))).isEqualTo(HOSTS);
            assertThat(kept(filtered.getInstance(Engine.class))).isBetween(1, HOSTS - 1);
        }
        assertThat(CompositionBenchmark.allocatedBytes(false)).isPositive();
    }

    private static int kept(Engine engine) throws ClassNotFoundException {
        var kept = 0;
        for (var i = 0; i < HOSTS; i++) {
            var host = Class.forName(String.format("%s.Host%03d", Composed.class.getPackageName(), i));
            if (engine.hasSystem(host, "move")) {
                kept++;
            }
        }
        return kept;
    }
}
