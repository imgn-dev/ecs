package be.imgn.ecs.benchmarks.optional;

import be.imgn.ecs.benchmarks.components.PositionFieldsBaseline;
import be.imgn.ecs.benchmarks.components.VelocityFieldsBaseline;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `fieldBaseline`: the generated system's loop over hand-written field implementations, loaded before the call and
/// written back after it, with the same per-table presence local for the optional velocity (read only).
final class FieldBaseline extends GeneratedSystem {
    private final FieldHost host;
    private final int position;
    private final PositionFieldsBaseline c0 = new PositionFieldsBaseline();
    private final int velocity;
    private final VelocityFieldsBaseline c1 = new VelocityFieldsBaseline();

    FieldBaseline(SystemInfo info, FieldHost host, int position, int velocity) {
        super(info, host);
        this.host = host;
        this.position = position;
        this.velocity = velocity;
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
            int f1 = table.column(velocity);
            boolean p1 = f1 >= 0;
            if (p1) {
                c1.attach(table, f1);
            }
            for (int row = 0; row < n; row++) {
                c0.row(row);
                if (p1) {
                    c1.row(row);
                }
                c0.load();
                if (p1) {
                    c1.load();
                }
                host.drift(c0, p1 ? c1 : null, delta);
                c0.store();
            }
        }
    }
}
