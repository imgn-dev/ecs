package be.imgn.ecs.benchmarks.query;

import be.imgn.ecs.spi.SystemInfo;

/// `idiomaticBaseline` of `scan`: for each body of the accessor shape, a nested loop indexing the bodies' columns
/// directly.
final class IdiomaticScan extends Counting {
    private final Bodies bodies;
    private final int position;

    IdiomaticScan(SystemInfo info, Bodies bodies, int position) {
        super(info);
        this.bodies = bodies;
        this.position = position;
    }

    @Override
    public void run(float delta) {
        for (int t = 0, count = tableCount; t < count; t++) {
            var table = tables[t];
            int n = table.size();
            if (n == 0) {
                continue;
            }
            var column = table.column(position);
            var x = table.floats(column);
            var y = table.floats(column + 1);
            for (int row = 0; row < n; row++) {
                scan(x[row], y[row]);
            }
        }
    }

    private void scan(float x, float y) {
        var near = 0;
        var tables = bodies.tables();
        for (int t = 0, count = bodies.count(); t < count; t++) {
            var table = tables[t];
            int n = table.size();
            var column = table.column(position);
            var xs = table.floats(column);
            var ys = table.floats(column + 1);
            for (int row = 0; row < n; row++) {
                if (Geometry.near(x, y, xs[row], ys[row])) {
                    near++;
                }
            }
        }
        count(near);
    }
}
