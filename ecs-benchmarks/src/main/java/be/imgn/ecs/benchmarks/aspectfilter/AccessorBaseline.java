package be.imgn.ecs.benchmarks.aspectfilter;

import be.imgn.ecs.benchmarks.components.HealthPointsBaseline;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `accessorBaseline`: the generated system's loop over a hand-written accessor implementation, matched by the
/// engine against the same aspect.
final class AccessorBaseline extends GeneratedSystem {
    private final AccessorHost host;
    private final int health;
    private final HealthPointsBaseline c0 = new HealthPointsBaseline();

    AccessorBaseline(SystemInfo info, AccessorHost host, int health) {
        super(info, host);
        this.host = host;
        this.health = health;
    }

    @Override
    public void run(float delta) {
        for (int t = 0, count = tableCount; t < count; t++) {
            var table = tables[t];
            int n = table.size();
            if (n == 0) {
                continue;
            }
            c0.attach(table, table.column(health));
            for (int row = 0; row < n; row++) {
                c0.row(row);
                host.hurt(c0);
            }
        }
    }
}
