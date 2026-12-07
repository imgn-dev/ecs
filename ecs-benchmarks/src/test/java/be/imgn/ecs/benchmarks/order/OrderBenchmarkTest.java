package be.imgn.ecs.benchmarks.order;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/// The synthetic group is valid and its order honours every phase and constraint, so the benchmark times a full
/// computation.
class OrderBenchmarkTest {

    @ParameterizedTest
    @CsvSource({"1000, false", "10000, false", "1000, true", "10000, true"})
    void theOrderHonoursPhasesAndConstraints(int count, boolean providerEdges) {
        var benchmark = new OrderBenchmark();
        benchmark.setUp(count, providerEdges);

        var order = benchmark.order().order(OrderBenchmark.GROUP);

        assertThat(order).hasSize(count);
        var position = new int[count];
        for (var i = 0; i < order.length; i++) {
            position[order[i]] = i;
        }
        var phases = OrderBenchmark.PHASES.size();
        for (var system = 0; system < count; system++) {
            if (system >= phases) {
                assertThat(position[system]).isGreaterThan(position[system - phases]);
            }
            if (system >= 1) {
                var earlierPhase = (system - 1) % phases < system % phases;
                if (earlierPhase) {
                    assertThat(position[system]).isGreaterThan(position[system - 1]);
                }
            }
        }
    }
}
