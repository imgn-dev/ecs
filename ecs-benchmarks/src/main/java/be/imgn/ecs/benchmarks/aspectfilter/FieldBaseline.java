package be.imgn.ecs.benchmarks.aspectfilter;

import be.imgn.ecs.benchmarks.components.HealthBaseline;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `fieldBaseline`: the generated system's loop over a hand-written field implementation, loaded before the call and
/// written back after it, matched by the engine against the same aspect.
final class FieldBaseline extends GeneratedSystem {
    private final FieldHost host;
    private final int health;
    private final HealthBaseline c0 = new HealthBaseline();

    FieldBaseline(SystemInfo info, FieldHost host, int health) {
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
            c0.attach(table.ints(table.column(health)));
            for (int row = 0; row < n; row++) {
                c0.row(row);
                c0.load();
                host.hurt(c0);
                c0.store();
            }
        }
    }
}
