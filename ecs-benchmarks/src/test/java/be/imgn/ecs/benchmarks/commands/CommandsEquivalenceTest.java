package be.imgn.ecs.benchmarks.commands;

import static be.imgn.ecs.benchmarks.commands.BaselineWorld.ENEMY;
import static be.imgn.ecs.benchmarks.commands.BaselineWorld.HEALTH;
import static be.imgn.ecs.benchmarks.commands.BaselineWorld.POSITION;
import static be.imgn.ecs.benchmarks.commands.BaselineWorld.VELOCITY;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.components.Enemy;
import be.imgn.ecs.benchmarks.components.Health;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.Velocity;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/// The baselines make exactly the changes the library makes, entity handles included, so their ratios compare equal
/// work.
class CommandsEquivalenceTest {

    private static final int ENTITIES = 1_000;
    // More than the range of hit points, so every entity respawns at least twice.
    private static final int TICKS = 250;

    @ParameterizedTest
    @EnumSource(Workload.class)
    void baselinesMakeTheLibrarysChanges(Workload workload) {
        var shape = after(
                workload,
                CommandsBenchmark::shapeBaseline,
                benchmark -> rows(benchmark.shape().world()));

        assertThat(shape).hasSize(ENTITIES);
        assertThat(shape)
                .isNotEqualTo(after(
                        workload,
                        benchmark -> {},
                        benchmark -> rows(benchmark.shape().world())));
        assertThat(after(
                        workload,
                        CommandsBenchmark::idiomaticBaseline,
                        benchmark -> rows(benchmark.idiomatic().world())))
                .isEqualTo(shape);
        assertThat(after(workload, CommandsBenchmark::library, benchmark -> rows(benchmark.world(), shape)))
                .isEqualTo(shape);
    }

    private static List<String> after(
            Workload workload, Consumer<CommandsBenchmark> method, Function<CommandsBenchmark, List<String>> rows) {
        var benchmark = new CommandsBenchmark();
        benchmark.setUp(workload, ENTITIES);
        try {
            for (var tick = 0; tick < TICKS; tick++) {
                method.accept(benchmark);
            }
            return rows.apply(benchmark);
        } finally {
            benchmark.tearDown();
        }
    }

    /// Every entity of the hand-written storage with its values, in handle order.
    private static List<String> rows(BaselineWorld world) {
        var rows = new ArrayList<String>();
        for (var table : world.tables()) {
            var p = table.column(POSITION);
            var v = table.column(VELOCITY);
            var h = table.column(HEALTH);
            for (var row = 0; row < table.size(); row++) {
                rows.add(row(
                        table.entities()[row],
                        table.floats(p)[row],
                        table.floats(p + 1)[row],
                        table.floats(v)[row],
                        table.floats(v + 1)[row],
                        table.ints(h)[row],
                        table.holds(ENEMY)));
            }
        }
        rows.sort(null);
        return rows;
    }

    /// The library's values of the entities the hand-written storage holds, failing on any it does not hold.
    private static List<String> rows(World world, List<String> expected) {
        var positions = world.store(Position.class);
        var velocities = world.store(Velocity.class);
        var healths = world.store(Health.class);
        var position = world.newValue(Position.class);
        var velocity = world.newValue(Velocity.class);
        var health = world.newValue(Health.class);
        assertThat(world.entityCount()).isEqualTo(expected.size());
        var rows = new ArrayList<String>();
        for (var line : expected) {
            var entity = Long.parseLong(line.substring(0, line.indexOf(' ')));
            positions.read(entity, position);
            velocities.read(entity, velocity);
            healths.read(entity, health);
            rows.add(row(
                    entity,
                    position.x(),
                    position.y(),
                    velocity.dx(),
                    velocity.dy(),
                    health.points,
                    world.has(entity, Enemy.class)));
        }
        return rows;
    }

    private static String row(long entity, float x, float y, float dx, float dy, int points, boolean enemy) {
        return String.format("%020d %s %s %s %s %d %b", entity, x, y, dx, dy, points, enemy);
    }
}
