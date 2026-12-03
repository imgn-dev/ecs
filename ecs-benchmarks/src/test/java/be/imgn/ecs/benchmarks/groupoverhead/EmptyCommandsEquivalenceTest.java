package be.imgn.ecs.benchmarks.groupoverhead;

import static be.imgn.ecs.benchmarks.groupoverhead.EmptyCommandsBenchmark.WITH;
import static be.imgn.ecs.benchmarks.groupoverhead.EmptyCommandsBenchmark.WITHOUT;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.TableProbe;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/// Both groups and every baseline compute exactly the same, so their ratios compare equal work.
class EmptyCommandsEquivalenceTest {

    private static final int ENTITIES = 100;
    private static final int TICKS = 3;

    @Test
    void bothGroupsAndTheirBaselinesMatch() {
        var with = after(WITH, EmptyCommandsBenchmark::accessor);

        assertThat(with).isNotEqualTo(after(WITH, benchmark -> {}));
        assertThat(after(WITHOUT, EmptyCommandsBenchmark::accessor)).isEqualTo(with);
        assertThat(after(WITH, EmptyCommandsBenchmark::accessorBaseline)).isEqualTo(with);
        assertThat(after(WITHOUT, EmptyCommandsBenchmark::accessorBaseline)).isEqualTo(with);
        assertThat(after(WITH, EmptyCommandsBenchmark::idiomaticBaseline)).isEqualTo(with);
    }

    private static String after(String commands, Consumer<EmptyCommandsBenchmark> method) {
        var benchmark = new EmptyCommandsBenchmark();
        benchmark.setUp(commands, ENTITIES);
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
