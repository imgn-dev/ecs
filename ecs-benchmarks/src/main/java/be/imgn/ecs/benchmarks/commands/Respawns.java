package be.imgn.ecs.benchmarks.commands;

import static java.util.Objects.requireNonNull;

import be.imgn.ecs.benchmarks.components.Health;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.Velocity;
import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/// `shapeBaseline`'s hand-written buffer: the respawns recorded during its loops, each the entity to destroy, the
/// operations of its replacement's creation run (one per added component, as the engine's buffer records them) and
/// the values of the replacement, copied through their members when recorded, as stores copy theirs; the arrays
/// double when full and keep their capacity.
final class Respawns {
    private static final int INITIAL_CAPACITY = 16;
    // The components a respawn adds, in record order: its creation run.
    private static final int[] RUN = {
        BaselineWorld.POSITION, BaselineWorld.VELOCITY, BaselineWorld.HEALTH, BaselineWorld.ENEMY
    };

    private long[] entities = new long[INITIAL_CAPACITY];
    // RUN.length operations per respawn, the engine's operation codes.
    private int[] codes = new int[INITIAL_CAPACITY * RUN.length];
    private float[] x = new float[INITIAL_CAPACITY];
    private float[] y = new float[INITIAL_CAPACITY];
    private float[] dx = new float[INITIAL_CAPACITY];
    private float[] dy = new float[INITIAL_CAPACITY];
    private int[] points = new int[INITIAL_CAPACITY];
    private int count;

    // The last creation run of the current apply that was looked up, as the engine's flush keeps it: its source
    // table, its operations at [memoFrom, memoFrom + memoLength), its target table and the target's columns.
    private @Nullable BaselineTable memoSource;
    private @Nullable BaselineTable memoTarget;
    private int memoFrom;
    private int memoLength;
    private int positionColumn;
    private int velocityColumn;
    private int healthColumn;

    /// Records the respawn of an entity.
    void record(long entity, Position position, Velocity velocity, Health health) {
        if (count == entities.length) {
            grow();
        }
        entities[count] = entity;
        for (var k = 0; k < RUN.length; k++) {
            codes[count * RUN.length + k] = RUN[k];
        }
        x[count] = position.x();
        y[count] = position.y();
        dx[count] = velocity.dx();
        dy[count] = velocity.dy();
        points[count] = health.points;
        count++;
    }

    /// Applies the respawns in record order, as the engine's flush applies a destruction, then a creation with the
    /// adds recorded right after it: the destruction; the table the adds end in and its columns, looked up as the
    /// flush looks them up, reached from the table without components through one cached transition per added
    /// component and for the tag, but only when the run differs from the last run looked up in this apply (in its
    /// source table, its length or one of its operations), the flush's memo; the creation straight in that table;
    /// then the values copied into its row, column by column, in record order. Then empties the buffer.
    void apply(BaselineWorld world) {
        memoSource = null;
        for (var i = 0; i < count; i++) {
            world.destroy(entities[i]);
            var table = target(world, world.root(), i * RUN.length, RUN.length);
            var entity = world.create(table);
            var row = world.rowOf(entity);
            table.floats(positionColumn)[row] = x[i];
            table.floats(positionColumn + 1)[row] = y[i];
            table.floats(velocityColumn)[row] = dx[i];
            table.floats(velocityColumn + 1)[row] = dy[i];
            table.ints(healthColumn)[row] = points[i];
        }
        count = 0;
    }

    // The table reached from `source` through the operations of [from, from + length); looks it and its columns up,
    // unless the memo holds the same run.
    private BaselineTable target(BaselineWorld world, BaselineTable source, int from, int length) {
        if (source != memoSource || length != memoLength || !sameOperations(from, memoFrom, length)) {
            var table = source;
            for (var k = from; k < from + length; k++) {
                if (!table.holds(codes[k])) {
                    table = world.withComponent(table, codes[k]);
                }
            }
            positionColumn = table.column(BaselineWorld.POSITION);
            velocityColumn = table.column(BaselineWorld.VELOCITY);
            healthColumn = table.column(BaselineWorld.HEALTH);
            memoSource = source;
            memoTarget = table;
            memoFrom = from;
            memoLength = length;
        }
        return requireNonNull(memoTarget);
    }

    private boolean sameOperations(int from, int other, int length) {
        for (var k = 0; k < length; k++) {
            if (codes[from + k] != codes[other + k]) {
                return false;
            }
        }
        return true;
    }

    private void grow() {
        var capacity = count * 2;
        entities = Arrays.copyOf(entities, capacity);
        codes = Arrays.copyOf(codes, capacity * RUN.length);
        x = Arrays.copyOf(x, capacity);
        y = Arrays.copyOf(y, capacity);
        dx = Arrays.copyOf(dx, capacity);
        dy = Arrays.copyOf(dy, capacity);
        points = Arrays.copyOf(points, capacity);
    }
}
