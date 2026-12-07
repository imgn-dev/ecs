package be.imgn.ecs.benchmarks.fieldkinds;

import be.imgn.ecs.benchmarks.components.OneBaseline;
import be.imgn.ecs.benchmarks.components.WideBaseline;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `accessorBaseline` of `WIDE`: the generated system's loop over hand-written accessor implementations.
final class AccessorWideBaseline extends GeneratedSystem {
    private final AccessorHost host;
    private final int one;
    private final OneBaseline c0 = new OneBaseline();
    private final int wide;
    private final WideBaseline c1 = new WideBaseline();

    AccessorWideBaseline(SystemInfo info, AccessorHost host, int one, int wide) {
        super(info, host);
        this.host = host;
        this.one = one;
        this.wide = wide;
    }

    @Override
    public void run(float delta) {
        for (int t = 0, count = tableCount; t < count; t++) {
            var table = tables[t];
            int n = table.size();
            if (n == 0) {
                continue;
            }
            c0.attach(table, table.column(one));
            c1.attach(table, table.column(wide));
            for (int row = 0; row < n; row++) {
                c0.row(row);
                c1.row(row);
                host.copy(c0, c1);
            }
        }
    }
}
