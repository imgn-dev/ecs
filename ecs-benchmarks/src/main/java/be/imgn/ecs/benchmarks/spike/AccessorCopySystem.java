package be.imgn.ecs.benchmarks.spike;

/**
 * The accessor model's system for {@code AccessorHost.copy} (W2): the plain cursor serves untracked tables, the
 * stamping one tables where {@code One} is tracked.
 */
final class AccessorCopySystem extends SpikeSystem {
    private final AccessorHost host;
    private final StampCounter counter;
    private final SpikeTable[] tables;
    private final OneCursor plain = new OneCursor();
    private final StampingOneCursor stamping = new StampingOneCursor();
    private final WideCursor wide = new WideCursor();

    AccessorCopySystem(AccessorHost host, StampCounter counter, SpikeTable[] tables) {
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
            var column = Layout.WIDE;
            wide.attach(
                    table.floats(column++),
                    table.floats(column++),
                    table.floats(column++),
                    table.floats(column++),
                    table.floats(column++),
                    table.floats(column++),
                    table.floats(column++),
                    table.floats(column++),
                    table.floats(column++),
                    table.floats(column++),
                    table.floats(column++),
                    table.floats(column++),
                    table.floats(column++),
                    table.floats(column++),
                    table.floats(column++),
                    table.floats(column++));
            if (table.tracked()) {
                stamping.attach(table.floats(Layout.VALUE), table.changed(), stamp);
                for (var row = 0; row < n; row++) {
                    stamping.row(row);
                    wide.row(row);
                    host.copy(stamping, wide);
                }
                if (stamping.touched()) {
                    table.raiseLatestStamp(stamp);
                }
            } else {
                plain.attach(table.floats(Layout.VALUE));
                for (var row = 0; row < n; row++) {
                    plain.row(row);
                    wide.row(row);
                    host.copy(plain, wide);
                }
            }
        }
    }
}
