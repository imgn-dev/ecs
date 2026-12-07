package be.imgn.ecs.benchmarks.phased;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.TableProbe;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/// The baselines compute exactly what the group computes, in the same order, so their ratios compare equal work.
class PhasedGroupEquivalenceTest {

    private static final int ENTITIES = 100;
    private static final int TICKS = 3;
    private static final int COUNTERS = 3;

    @Test
    void baselinesMatchTheGroup() {
        var library = after(PhasedGroupBenchmark::library);

        assertThat(library.tables()).isNotEqualTo(after(benchmark -> {}).tables());
        assertThat(library.ticks()).isEqualTo((long) TICKS * COUNTERS);
        assertThat(after(PhasedGroupBenchmark::shapeBaseline)).isEqualTo(library);
        assertThat(after(PhasedGroupBenchmark::idiomaticBaseline)).isEqualTo(library);
    }

    private static State after(Consumer<PhasedGroupBenchmark> method) {
        var benchmark = new PhasedGroupBenchmark();
        benchmark.setUp(ENTITIES);
        try {
            for (var tick = 0; tick < TICKS; tick++) {
                method.accept(benchmark);
            }
            return new State(TableProbe.snapshot(), benchmark.ticks());
        } finally {
            benchmark.tearDown();
        }
    }

    private record State(String tables, long ticks) {}
}
