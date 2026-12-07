package be.imgn.ecs.benchmarks.interval;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `idiomaticBaseline`: the interval system's accumulator around W1's `move` indexing the accessor shape's columns
/// directly.
final class IdiomaticBaseline extends GeneratedSystem {
    private double accumulator;
    private final int position;
    private final int velocity;

    IdiomaticBaseline(SystemInfo info, int position, int velocity) {
        super(info, Harness.NO_HOST);
        this.position = position;
        this.velocity = velocity;
    }

    @Override
    public void run(float tickDelta) {
        accumulator = Math.min(accumulator + tickDelta, 2.0 * IntervalSystemBenchmark.INTERVAL);
        if (accumulator < IntervalSystemBenchmark.INTERVAL) {
            return;
        }
        accumulator -= IntervalSystemBenchmark.INTERVAL;
        float delta = IntervalSystemBenchmark.INTERVAL;
        for (int t = 0, count = tableCount; t < count; t++) {
            var table = tables[t];
            int n = table.size();
            if (n == 0) {
                continue;
            }
            var p = table.column(position);
            var v = table.column(velocity);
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
