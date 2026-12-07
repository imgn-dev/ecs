package be.imgn.ecs.benchmarks.noentity;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/// The baselines call each host method once per operation, as a tick of the group does.
class NoEntitySystemEquivalenceTest {

    private static final int TICKS = 3;

    @Test
    void everyMethodCallsEachHostMethodOncePerOperation() {
        assertThat(after(NoEntitySystemBenchmark::accessor)).isEqualTo((long) TICKS * Counters.SYSTEMS);
        assertThat(after(NoEntitySystemBenchmark::accessorBaseline)).isEqualTo((long) TICKS * Counters.SYSTEMS);
        assertThat(after(NoEntitySystemBenchmark::idiomaticBaseline)).isEqualTo((long) TICKS * Counters.SYSTEMS);
    }

    private static long after(Consumer<NoEntitySystemBenchmark> method) {
        var benchmark = new NoEntitySystemBenchmark();
        benchmark.setUp();
        try {
            for (var tick = 0; tick < TICKS; tick++) {
                method.accept(benchmark);
            }
            return benchmark.total();
        } finally {
            benchmark.tearDown();
        }
    }
}
