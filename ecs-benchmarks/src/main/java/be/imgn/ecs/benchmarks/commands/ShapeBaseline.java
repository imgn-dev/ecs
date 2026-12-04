package be.imgn.ecs.benchmarks.commands;

import static be.imgn.ecs.benchmarks.commands.BaselineWorld.ENEMY;
import static be.imgn.ecs.benchmarks.commands.BaselineWorld.HEALTH;
import static be.imgn.ecs.benchmarks.commands.BaselineWorld.POSITION;
import static be.imgn.ecs.benchmarks.commands.BaselineWorld.VELOCITY;

import be.imgn.ecs.benchmarks.components.Health;
import be.imgn.ecs.benchmarks.components.HealthBaseline;
import be.imgn.ecs.benchmarks.components.PositionBaseline;
import be.imgn.ecs.benchmarks.components.VelocityBaseline;

/// `shapeBaseline`: the generated systems' three loops over hand-written storage, `Position` and `Velocity` through
/// accessor implementations attached per table, `Health` loaded before the host call and written back after it (not
/// for `respawn`, which reads it); `respawn` records into a hand-written buffer, applied after the loops as the
/// engine's flush applies its buffer, its lookups reused across identical runs as the flush's memo reuses them:
/// see [Respawns#apply(BaselineWorld)].
final class ShapeBaseline {
    private final CommandsHost host;
    private final int top;
    private final BaselineWorld world = new BaselineWorld();
    private final Respawns respawns = new Respawns();
    private final BaselineTable[] moveTables;
    private final BaselineTable[] healthTables;
    private final PositionBaseline moved = new PositionBaseline();
    private final VelocityBaseline moving = new VelocityBaseline();
    private final HealthBaseline decayed = new HealthBaseline();
    private final HealthBaseline current = new HealthBaseline();
    // The values of a respawned entity, as the host keeps its own.
    private final PositionBaseline position = new PositionBaseline();
    private final VelocityBaseline velocity = new VelocityBaseline();
    private final Health health = new Health();

    /// Creates the entities as the benchmark creates the library's, through the same transitions.
    ShapeBaseline(CommandsHost host, int top, int entities) {
        this.host = host;
        this.top = top;
        for (var i = 0; i < entities; i++) {
            var entity = world.create();
            var row = world.add(entity, POSITION);
            var table = world.tableOf(entity);
            var column = table.column(POSITION);
            table.floats(column)[row] = i;
            table.floats(column + 1)[row] = -i;
            row = world.add(entity, VELOCITY);
            table = world.tableOf(entity);
            column = table.column(VELOCITY);
            table.floats(column)[row] = 1;
            table.floats(column + 1)[row] = CommandsHost.SLOW;
            row = world.add(entity, HEALTH);
            table = world.tableOf(entity);
            table.ints(table.column(HEALTH))[row] = CommandsBenchmark.points(i, top);
            world.add(entity, ENEMY);
        }
        moveTables = world.matching(1 << POSITION | 1 << VELOCITY);
        healthTables = world.matching(1 << HEALTH);
    }

    BaselineWorld world() {
        return world;
    }

    void run(float delta) {
        for (var table : moveTables) {
            int n = table.size();
            if (n == 0) {
                continue;
            }
            var p = table.column(POSITION);
            var v = table.column(VELOCITY);
            moved.attach(table.floats(p), table.floats(p + 1));
            moving.attach(table.floats(v), table.floats(v + 1));
            for (int row = 0; row < n; row++) {
                moved.row(row);
                moving.row(row);
                host.move(moved, moving, delta);
            }
        }
        for (var table : healthTables) {
            int n = table.size();
            if (n == 0) {
                continue;
            }
            decayed.attach(table.ints(table.column(HEALTH)));
            for (int row = 0; row < n; row++) {
                decayed.row(row);
                decayed.load();
                host.decay(decayed);
                decayed.store();
            }
        }
        for (var table : healthTables) {
            int n = table.size();
            if (n == 0) {
                continue;
            }
            current.attach(table.ints(table.column(HEALTH)));
            long[] entities = table.entities();
            for (int row = 0; row < n; row++) {
                current.row(row);
                current.load();
                respawn(current, entities[row]);
            }
        }
        respawns.apply(world);
    }

    // The host's respawn, recording into the hand-written buffer instead of Commands and stores.
    private void respawn(Health current, long entity) {
        if (current.points <= 0) {
            position.x(0);
            position.y(0);
            velocity.dx(1);
            velocity.dy(CommandsHost.SLOW);
            health.points = top;
            respawns.record(entity, position, velocity, health);
        }
    }
}
