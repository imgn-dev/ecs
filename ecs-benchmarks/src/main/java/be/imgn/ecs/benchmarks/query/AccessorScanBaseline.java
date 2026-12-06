package be.imgn.ecs.benchmarks.query;

import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionBaseline;
import be.imgn.ecs.spi.SystemInfo;

/// `accessorBaseline` of `scan`: the generated loop over a hand-written accessor implementation, and for each body a
/// nested loop over the bodies' tables, each table's columns fetched once and its rows copied into the scratch value
/// through its setters.
final class AccessorScanBaseline extends Counting {
    private final Bodies bodies;
    private final int position;
    private final PositionBaseline c0 = new PositionBaseline();
    private final Position other;

    AccessorScanBaseline(SystemInfo info, Bodies bodies, int position, Position other) {
        super(info);
        this.bodies = bodies;
        this.position = position;
        this.other = other;
    }

    @Override
    public void run(float delta) {
        for (int t = 0, count = tableCount; t < count; t++) {
            var table = tables[t];
            int n = table.size();
            if (n == 0) {
                continue;
            }
            c0.attach(table, table.column(position));
            for (int row = 0; row < n; row++) {
                c0.row(row);
                scan(c0);
            }
        }
    }

    private void scan(Position position) {
        var x = position.x();
        var y = position.y();
        var near = 0;
        var tables = bodies.tables();
        for (int t = 0, count = bodies.count(); t < count; t++) {
            var table = tables[t];
            int n = table.size();
            if (n == 0) {
                continue;
            }
            var first = table.column(this.position);
            var xs = table.floats(first);
            var ys = table.floats(first + 1);
            for (int row = 0; row < n; row++) {
                other.x(xs[row]);
                other.y(ys[row]);
                if (Geometry.near(x, y, other.x(), other.y())) {
                    near++;
                }
            }
        }
        count(near);
    }
}
