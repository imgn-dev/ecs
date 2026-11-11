package be.imgn.ecs.benchmarks.spike;

/**
 * The accessor model's system for {@code AccessorHost.moveLarge} (W4): per table, the cursors take the column arrays;
 * per row, their row; the plain cursor serves untracked tables, the stamping one tracked tables.
 */
final class AccessorLargeMoveSystem extends SpikeSystem {
    private final AccessorHost host;
    private final StampCounter counter;
    private final SpikeTable[] tables;
    private final PositionCursor plain = new PositionCursor();
    private final StampingPositionCursor stamping = new StampingPositionCursor();
    private final VelocityCursor velocity = new VelocityCursor();

    AccessorLargeMoveSystem(AccessorHost host, StampCounter counter, SpikeTable[] tables) {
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
            velocity.attach(table.floats(Layout.DX), table.floats(Layout.DY));
            if (table.tracked()) {
                stamping.attach(table.floats(Layout.X), table.floats(Layout.Y), table.changed(), stamp);
                for (var row = 0; row < n; row++) {
                    stamping.row(row);
                    velocity.row(row);
                    host.moveLarge(stamping, velocity, delta);
                }
                if (stamping.touched()) {
                    table.raiseLatestStamp(stamp);
                }
            } else {
                plain.attach(table.floats(Layout.X), table.floats(Layout.Y));
                for (var row = 0; row < n; row++) {
                    plain.row(row);
                    velocity.row(row);
                    host.moveLarge(plain, velocity, delta);
                }
            }
        }
    }
}
