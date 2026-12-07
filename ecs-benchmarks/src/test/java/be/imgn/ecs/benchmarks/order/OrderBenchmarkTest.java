package be.imgn.ecs.benchmarks.order;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/// The synthetic group is valid and its order honours every phase and constraint, so the benchmark times a full
/// computation.
class OrderBenchmarkTest {

    @ParameterizedTest
    @ValueSource(ints = {1_000, 10_000})
    void theOrderHonoursPhasesAndConstraints(int count) {
        var benchmark = new OrderBenchmark();
        benchmark.setUp(count);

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
