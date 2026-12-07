package be.imgn.ecs.benchmarks.phased;

import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.ecs.spi.Table;

/// `idiomaticBaseline`: the group's 24 loops indexing each shape's columns directly and its three counters, in the
/// group's defined order, without dispatch.
final class IdiomaticBaseline extends GeneratedSystem {
    private final Ticks host;
    private final int[] accessor;
    private final int[] field;

    /// Creates the loop.
    ///
    /// @param info the loop's metadata, requiring every component of both shapes
    /// @param host the counters
    /// @param accessor the accessor shape's component ids of `Position`, `Velocity`, `One` and `Target`, in that
    /// order
    /// @param field the field shape's component ids, in the same order
    IdiomaticBaseline(SystemInfo info, Ticks host, int[] accessor, int[] field) {
        super(info, host);
        this.host = host;
        this.accessor = accessor.clone();
        this.field = field.clone();
    }

    @Override
    public void run(float delta) {
        phase(delta);
        host.countPre();
        host.countUpdate();
        phase(delta);
        phase(delta);
        host.countPost();
    }

    // A phase's eight systems: each kernel over the accessor shape, then over the field shape.
    private void phase(float delta) {
        move(accessor, delta);
        move(field, delta);
        weigh(accessor);
        weigh(field);
        aim(accessor);
        aim(field);
        damp(accessor, delta);
        damp(field, delta);
    }

    private void move(int[] ids, float delta) {
        for (int t = 0, count = tableCount; t < count; t++) {
            var table = tables[t];
            int n = table.size();
            if (n == 0) {
                continue;
            }
            var x = table.floats(table.column(ids[0]));
            var y = table.floats(table.column(ids[0]) + 1);
            var dx = table.floats(table.column(ids[1]));
            var dy = table.floats(table.column(ids[1]) + 1);
            for (int row = 0; row < n; row++) {
                x[row] += dx[row] * delta;
                y[row] += dy[row] * delta;
            }
        }
    }

    private void weigh(int[] ids) {
        for (int t = 0, count = tableCount; t < count; t++) {
            var table = tables[t];
            int n = table.size();
            if (n == 0) {
                continue;
            }
            var x = table.floats(table.column(ids[0]));
            var dy = table.floats(table.column(ids[1]) + 1);
            var one = table.floats(table.column(ids[2]));
            for (int row = 0; row < n; row++) {
                one[row] = x[row] * Kernels.HALF + dy[row];
            }
        }
    }

    private void aim(int[] ids) {
        for (int t = 0, count = tableCount; t < count; t++) {
            var table = tables[t];
            int n = table.size();
            if (n == 0) {
                continue;
            }
            var y = table.floats(table.column(ids[0]) + 1);
            var dx = table.floats(table.column(ids[1]));
            var one = table.floats(table.column(ids[2]));
            var target = targets(table, ids[Kernels.TARGET]);
            for (int row = 0; row < n; row++) {
                target[row] ^= Float.floatToRawIntBits(y[row] + dx[row] * one[row]);
            }
        }
    }

    private void damp(int[] ids, float delta) {
        for (int t = 0, count = tableCount; t < count; t++) {
            var table = tables[t];
            int n = table.size();
            if (n == 0) {
                continue;
            }
            var dx = table.floats(table.column(ids[1]));
            var dy = table.floats(table.column(ids[1]) + 1);
            var one = table.floats(table.column(ids[2]));
            for (int row = 0; row < n; row++) {
                dx[row] = dx[row] - dx[row] * Kernels.DRAG * delta + one[row] * Kernels.NUDGE;
                dy[row] -= dy[row] * Kernels.DRAG * delta;
            }
        }
    }

    private static long[] targets(Table table, int id) {
        return table.longs(table.column(id));
    }
}
