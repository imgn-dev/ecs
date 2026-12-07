package be.imgn.ecs.benchmarks.fieldkinds;

import be.imgn.ecs.benchmarks.components.MixedBaseline;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `accessorBaseline` of `MIXED`: the generated system's loop over a hand-written accessor implementation.
final class AccessorMixedBaseline extends GeneratedSystem {
    private final AccessorHost host;
    private final int mixed;
    private final MixedBaseline c0 = new MixedBaseline();

    AccessorMixedBaseline(SystemInfo info, AccessorHost host, int mixed) {
        super(info, host);
        this.host = host;
        this.mixed = mixed;
    }

    @Override
    public void run(float delta) {
        for (int t = 0, count = tableCount; t < count; t++) {
            var table = tables[t];
            int n = table.size();
            if (n == 0) {
                continue;
            }
            c0.attach(table, table.column(mixed));
            for (int row = 0; row < n; row++) {
                c0.row(row);
                host.update(c0, delta);
            }
        }
    }
}
