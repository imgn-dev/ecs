package be.imgn.ecs.benchmarks.commands;

import be.imgn.ecs.benchmarks.components.Health;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.Velocity;
import java.util.Arrays;

/// `shapeBaseline`'s hand-written buffer: the respawns recorded during its loops, each the entity to destroy and
/// the values of its replacement, copied through their members when recorded, as stores copy theirs; the arrays
/// double when full and keep their capacity.
final class Respawns {
    private static final int INITIAL_CAPACITY = 16;

    private long[] entities = new long[INITIAL_CAPACITY];
    private float[] x = new float[INITIAL_CAPACITY];
    private float[] y = new float[INITIAL_CAPACITY];
    private float[] dx = new float[INITIAL_CAPACITY];
    private float[] dy = new float[INITIAL_CAPACITY];
    private int[] points = new int[INITIAL_CAPACITY];
    private int count;

    /// Records the respawn of an entity.
    void record(long entity, Position position, Velocity velocity, Health health) {
        if (count == entities.length) {
            grow();
        }
        entities[count] = entity;
        x[count] = position.x();
        y[count] = position.y();
        dx[count] = velocity.dx();
        dy[count] = velocity.dy();
        points[count] = health.points;
        count++;
    }

    /// Applies the respawns in record order, as the engine's flush applies a destruction, then a creation with the
    /// adds recorded right after it: the destruction; the table the adds end in, reached from the table without
    /// components through one cached transition per added component and for the tag; the creation straight in that
    /// table; then the values copied into its row, column by column, in record order. Then empties the buffer.
    void apply(BaselineWorld world) {
        for (var i = 0; i < count; i++) {
            world.destroy(entities[i]);
            var table = world.root();
            table = world.withComponent(table, BaselineWorld.POSITION);
            table = world.withComponent(table, BaselineWorld.VELOCITY);
            table = world.withComponent(table, BaselineWorld.HEALTH);
            table = world.withComponent(table, BaselineWorld.ENEMY);
            var entity = world.create(table);
            var row = world.rowOf(entity);
            var column = table.column(BaselineWorld.POSITION);
            table.floats(column)[row] = x[i];
            table.floats(column + 1)[row] = y[i];
            column = table.column(BaselineWorld.VELOCITY);
            table.floats(column)[row] = dx[i];
            table.floats(column + 1)[row] = dy[i];
            table.ints(table.column(BaselineWorld.HEALTH))[row] = points[i];
        }
        count = 0;
    }

    private void grow() {
        var capacity = count * 2;
        entities = Arrays.copyOf(entities, capacity);
        x = Arrays.copyOf(x, capacity);
        y = Arrays.copyOf(y, capacity);
        dx = Arrays.copyOf(dx, capacity);
        dy = Arrays.copyOf(dy, capacity);
        points = Arrays.copyOf(points, capacity);
    }
}
