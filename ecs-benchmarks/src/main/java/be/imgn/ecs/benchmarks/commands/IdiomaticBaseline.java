package be.imgn.ecs.benchmarks.commands;

import static be.imgn.ecs.benchmarks.commands.BaselineWorld.ENEMY;
import static be.imgn.ecs.benchmarks.commands.BaselineWorld.HEALTH;
import static be.imgn.ecs.benchmarks.commands.BaselineWorld.POSITION;
import static be.imgn.ecs.benchmarks.commands.BaselineWorld.VELOCITY;

import java.util.Arrays;

/// `idiomaticBaseline`: the three loops indexing the columns of the one table every entity lives in, then each
/// respawned entity destroyed and created straight in that table, with no intermediate move.
final class IdiomaticBaseline {
    private static final int INITIAL_CAPACITY = 16;

    private final int top;
    private final BaselineWorld world = new BaselineWorld();
    private final BaselineTable table;
    private final int position;
    private final int velocity;
    private final int health;
    private long[] respawns = new long[INITIAL_CAPACITY];

    /// Creates the entities with the values the benchmark gives the library's, straight in their table.
    IdiomaticBaseline(int top, int entities) {
        this.top = top;
        table = world.table(1 << POSITION | 1 << VELOCITY | 1 << HEALTH | 1 << ENEMY);
        position = table.column(POSITION);
        velocity = table.column(VELOCITY);
        health = table.column(HEALTH);
        for (var i = 0; i < entities; i++) {
            world.create(table);
            var row = table.size() - 1;
            table.floats(position)[row] = i;
            table.floats(position + 1)[row] = -i;
            table.floats(velocity)[row] = 1;
            table.floats(velocity + 1)[row] = CommandsHost.SLOW;
            table.ints(health)[row] = CommandsBenchmark.points(i, top);
        }
    }

    BaselineWorld world() {
        return world;
    }

    void run(float delta) {
        int n = table.size();
        var x = table.floats(position);
        var y = table.floats(position + 1);
        var dx = table.floats(velocity);
        var dy = table.floats(velocity + 1);
        var points = table.ints(health);
        for (int row = 0; row < n; row++) {
            x[row] += dx[row] * delta;
            y[row] += dy[row] * delta;
        }
        for (int row = 0; row < n; row++) {
            points[row]--;
        }
        var entities = table.entities();
        var count = 0;
        for (int row = 0; row < n; row++) {
            if (points[row] <= 0) {
                if (count == respawns.length) {
                    respawns = Arrays.copyOf(respawns, count * 2);
                }
                respawns[count++] = entities[row];
            }
        }
        for (var i = 0; i < count; i++) {
            world.destroy(respawns[i]);
            world.create(table);
            var row = table.size() - 1;
            table.floats(position)[row] = 0;
            table.floats(position + 1)[row] = 0;
            table.floats(velocity)[row] = 1;
            table.floats(velocity + 1)[row] = CommandsHost.SLOW;
            table.ints(health)[row] = top;
        }
    }
}
