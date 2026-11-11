package be.imgn.ecs.benchmarks.spike;

/** The idiomatic loop of W1 and W3: the arrays indexed directly; stamps where {@code Position} is tracked. */
final class IdiomaticMoveSystem extends SpikeSystem {
    private final StampCounter counter;
    private final SpikeTable[] tables;

    IdiomaticMoveSystem(StampCounter counter, SpikeTable[] tables) {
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
                    var x = px[row] + vx[row] * delta;
                    var y = py[row] + vy[row] * delta;
                    var differences = (Float.floatToRawIntBits(x) ^ Float.floatToRawIntBits(px[row]))
                            | (Float.floatToRawIntBits(y) ^ Float.floatToRawIntBits(py[row]));
                    if (differences != 0) {
                        changed[row] = stamp;
                        touched = true;
                    }
                    px[row] = x;
                    py[row] = y;
                }
                if (touched) {
                    table.raiseLatestStamp(stamp);
                }
            } else {
                for (var row = 0; row < n; row++) {
                    px[row] += vx[row] * delta;
                    py[row] += vy[row] * delta;
                }
            }
        }
    }
}
