package be.imgn.ecs.benchmarks.groupoverhead;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.TableProbe;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/// The baselines compute exactly what the generated systems compute, so their ratios compare equal work.
class GroupOverheadEquivalenceTest {

    private static final int ENTITIES = 100;
    private static final int TICKS = 3;

    @Test
    void baselinesMatchTheGroup() {
        var accessor = after(GroupOverheadBenchmark::accessor);

        assertThat(accessor).isNotEqualTo(after(benchmark -> {}));
        assertThat(after(GroupOverheadBenchmark::accessorBaseline)).isEqualTo(accessor);
        assertThat(after(GroupOverheadBenchmark::idiomaticBaseline)).isEqualTo(accessor);
    }

    private static String after(Consumer<GroupOverheadBenchmark> method) {
        var benchmark = new GroupOverheadBenchmark();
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
