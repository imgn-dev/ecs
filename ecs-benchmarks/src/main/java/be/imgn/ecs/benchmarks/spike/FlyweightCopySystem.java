package be.imgn.ecs.benchmarks.spike;

import be.imgn.ecs.benchmarks.spike.components.One;
import be.imgn.ecs.benchmarks.spike.components.Wide;

/**
 * {@code $FlyweightHost$$copy$$System} (W2): every field of the {@code @Read Wide} is loaded and one is used; the
 * stamping variant serves tables where {@code One} is tracked.
 */
final class FlyweightCopySystem extends SpikeSystem {
    private final FlyweightHost host;
    private final StampCounter counter;
    private final SpikeTable[] tables;
    private final One one = new One();
    private final Wide wide = new Wide();

    FlyweightCopySystem(FlyweightHost host, StampCounter counter, SpikeTable[] tables) {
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
            var value = table.floats(Layout.VALUE);
            var column = Layout.WIDE;
            var w0 = table.floats(column++);
            var w1 = table.floats(column++);
            var w2 = table.floats(column++);
            var w3 = table.floats(column++);
            var w4 = table.floats(column++);
            var w5 = table.floats(column++);
            var w6 = table.floats(column++);
            var w7 = table.floats(column++);
            var w8 = table.floats(column++);
            var w9 = table.floats(column++);
            var w10 = table.floats(column++);
            var w11 = table.floats(column++);
            var w12 = table.floats(column++);
            var w13 = table.floats(column++);
            var w14 = table.floats(column++);
            var w15 = table.floats(column++);
            if (table.tracked()) {
                var changed = table.changed();
                var touched = false;
                for (var row = 0; row < n; row++) {
                    OneColumns.load(one, value, row);
                    WideColumns.load(wide, w0, w1, w2, w3, w4, w5, w6, w7, w8, w9, w10, w11, w12, w13, w14, w15, row);
                    host.copy(one, wide);
                    if (OneColumns.storeChanged(one, value, row)) {
                        changed[row] = stamp;
                        touched = true;
                    }
                }
                if (touched) {
                    table.raiseLatestStamp(stamp);
                }
            } else {
                for (var row = 0; row < n; row++) {
                    OneColumns.load(one, value, row);
                    WideColumns.load(wide, w0, w1, w2, w3, w4, w5, w6, w7, w8, w9, w10, w11, w12, w13, w14, w15, row);
                    host.copy(one, wide);
                    OneColumns.store(one, value, row);
                }
            }
        }
    }
}
