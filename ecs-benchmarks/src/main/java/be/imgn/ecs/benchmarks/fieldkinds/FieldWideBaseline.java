package be.imgn.ecs.benchmarks.fieldkinds;

import be.imgn.ecs.benchmarks.components.OneFieldsBaseline;
import be.imgn.ecs.benchmarks.components.WideFieldsBaseline;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `fieldBaseline` of `WIDE`: the generated system's loop over hand-written field implementations, loaded before
/// the call, `OneFields` written back after it (`WideFields` is read only).
final class FieldWideBaseline extends GeneratedSystem {
    private final FieldHost host;
    private final int one;
    private final OneFieldsBaseline c0 = new OneFieldsBaseline();
    private final int wide;
    private final WideFieldsBaseline c1 = new WideFieldsBaseline();

    FieldWideBaseline(SystemInfo info, FieldHost host, int one, int wide) {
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
                c0.load();
                c1.load();
                host.copy(c0, c1);
                c0.store();
            }
        }
    }
}
