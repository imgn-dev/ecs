package be.imgn.ecs.benchmarks.optional;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `idiomaticBaseline`: `drift` indexing the accessor shape's columns directly, skipping the tables without a
/// velocity.
final class IdiomaticBaseline extends GeneratedSystem {
    private final int position;
    private final int velocity;

    IdiomaticBaseline(SystemInfo info, int position, int velocity) {
        super(info, Harness.NO_HOST);
        this.position = position;
        this.velocity = velocity;
    }

    @Override
    public void run(float delta) {
        for (int t = 0, count = tableCount; t < count; t++) {
            var table = tables[t];
            int n = table.size();
            var v = table.column(velocity);
            if (n == 0 || v < 0) {
                continue;
            }
            var p = table.column(position);
            var x = table.floats(p);
            var y = table.floats(p + 1);
            var dx = table.floats(v);
            var dy = table.floats(v + 1);
            for (int row = 0; row < n; row++) {
                x[row] += dx[row] * delta;
                y[row] += dy[row] * delta;
            }
        }
    }
}
