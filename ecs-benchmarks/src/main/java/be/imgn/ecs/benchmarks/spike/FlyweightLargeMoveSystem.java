package be.imgn.ecs.benchmarks.spike;

import be.imgn.ecs.benchmarks.spike.components.Position;
import be.imgn.ecs.benchmarks.spike.components.Velocity;

/**
 * {@code $FlyweightHost$$moveLarge$$System} (W4): the loop of vision §4.3, with the stamping variant for tables where
 * {@code Position} is tracked.
 */
final class FlyweightLargeMoveSystem extends SpikeSystem {
    private final FlyweightHost host;
    private final StampCounter counter;
    private final SpikeTable[] tables;
    private final Position position = new Position();
    private final Velocity velocity = new Velocity();

    FlyweightLargeMoveSystem(FlyweightHost host, StampCounter counter, SpikeTable[] tables) {
        this.host = host;
        this.counter = counter;
        this.tables = tables;
    }

    @Override
    void run(float delta) {
        var stamp = counter.advance();
        for (int t = 0, count = tables.length; t < count; t++) {
            var table = tables[t];
            var n = table.size();
            if (n == 0) {
                continue;
            }
            var px = table.floats(Layout.X);
            var py = table.floats(Layout.Y);
            var vx = table.floats(Layout.DX);
            var vy = table.floats(Layout.DY);
            if (table.tracked()) {
                var changed = table.changed();
                var touched = false;
                for (var row = 0; row < n; row++) {
                    PositionColumns.load(position, px, py, row);
                    VelocityColumns.load(velocity, vx, vy, row);
                    host.moveLarge(position, velocity, delta);
                    if (PositionColumns.storeChanged(position, px, py, row)) {
                        changed[row] = stamp;
                        touched = true;
                    }
                }
                if (touched) {
                    table.raiseLatestStamp(stamp);
                }
            } else {
                for (var row = 0; row < n; row++) {
                    PositionColumns.load(position, px, py, row);
                    VelocityColumns.load(velocity, vx, vy, row);
                    host.moveLarge(position, velocity, delta);
                    PositionColumns.store(position, px, py, row);
                }
            }
        }
    }
}
