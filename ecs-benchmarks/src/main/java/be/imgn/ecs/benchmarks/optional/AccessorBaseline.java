package be.imgn.ecs.benchmarks.optional;

import be.imgn.ecs.benchmarks.components.PositionBaseline;
import be.imgn.ecs.benchmarks.components.VelocityBaseline;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `accessorBaseline`: the generated system's loop over hand-written accessor implementations, with the same
/// per-table presence local for the optional velocity.
final class AccessorBaseline extends GeneratedSystem {
    private final AccessorHost host;
    private final int position;
    private final PositionBaseline c0 = new PositionBaseline();
    private final int velocity;
    private final VelocityBaseline c1 = new VelocityBaseline();

    AccessorBaseline(SystemInfo info, AccessorHost host, int position, int velocity) {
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
                host.drift(c0, p1 ? c1 : null, delta);
            }
        }
    }
}
