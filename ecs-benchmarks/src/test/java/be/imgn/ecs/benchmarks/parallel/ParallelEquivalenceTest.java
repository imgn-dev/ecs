package be.imgn.ecs.benchmarks.parallel;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.components.Link2;
import be.imgn.ecs.benchmarks.components.Load5;
import be.imgn.ecs.benchmarks.components.LoadFields7;
import be.imgn.ecs.benchmarks.components.Particle;
import be.imgn.ecs.benchmarks.components.ParticleFields;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionFields;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/// The hand-written parallel baselines compute exactly what the systems compute, on any number of participants.
class ParallelEquivalenceTest {

    private static final int ENTITIES = 5_000;
    private static final int TICKS = 3;

    @ParameterizedTest
    @ValueSource(ints = {1, 3})
    void heavyBaselinesMatchTheSystems(int participants) {
        var benchmark = new ParallelHeavyBenchmark();
        benchmark.setUp(ENTITIES, participants);
        try {
            for (var tick = 0; tick < TICKS; tick++) {
                benchmark.accessor();
                benchmark.accessorBaseline();
                benchmark.field();
                benchmark.fieldBaseline();
            }
            var world = benchmark.rig().engine().world();
            var accessor = Sums.of(world, Particle.class, Particle::x);
            assertThat(accessor).isNotEqualTo(ENTITIES * 0.5);
            assertThat(Sums.of(benchmark.accessorColumn())).isEqualTo(accessor);
            assertThat(Sums.of(world, ParticleFields.class, particle -> particle.x))
                    .isEqualTo(accessor);
            assertThat(Sums.of(benchmark.fieldColumn())).isEqualTo(accessor);
        } finally {
            benchmark.tearDown();
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 3})
    void lightBaselinesMatchTheSystems(int participants) {
        var benchmark = new ParallelLightBenchmark();
        benchmark.setUp(ENTITIES, participants);
        try {
            for (var tick = 0; tick < TICKS; tick++) {
                benchmark.accessor();
                benchmark.accessorBaseline();
                benchmark.field();
                benchmark.fieldBaseline();
            }
            var world = benchmark.rig().engine().world();
            var accessor = Sums.of(world, Position.class, Position::y);
            assertThat(Sums.of(benchmark.accessorColumn())).isEqualTo(accessor);
            assertThat(Sums.of(world, PositionFields.class, position -> position.y))
                    .isEqualTo(accessor);
            assertThat(Sums.of(benchmark.fieldColumn())).isEqualTo(accessor);
        } finally {
            benchmark.tearDown();
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 3})
    void independentAndChainBaselinesMatchTheSystems(int participants) {
        var independent = new IndependentSystemsBenchmark();
        independent.setUp(ENTITIES, participants);
        var chains = new ChainsBenchmark();
        chains.setUp(ENTITIES, participants);
        var light = new LightLoads();
        light.setUp(ENTITIES, participants);
        try {
            for (var tick = 0; tick < TICKS; tick++) {
                independent.accessor();
                independent.accessorBaseline();
                chains.accessor();
                chains.accessorBaseline();
                light.accessor();
                light.accessorBaseline();
                light.field();
                light.fieldBaseline();
            }
            var load = Sums.of(independent.rig().engine().world(), Load5.class, Load5::v);
            assertThat(load).isPositive();
            assertThat(Sums.of(independent.column(5))).isEqualTo(load);
            var link = Sums.of(chains.rig().engine().world(), Link2.class, Link2::v);
            assertThat(link).isGreaterThan(load);
            assertThat(Sums.of(chains.column(2))).isEqualTo(link);
            var lightWorld = light.rig().engine().world();
            var lightLoad = Sums.of(lightWorld, LoadFields7.class, value -> value.v);
            assertThat(lightLoad).isPositive();
            assertThat(Sums.of(light.fieldColumn(7))).isEqualTo(lightLoad);
            assertThat(Sums.of(light.column(7))).isEqualTo(lightLoad);
        } finally {
            independent.tearDown();
            chains.tearDown();
            light.close();
        }
    }
}
