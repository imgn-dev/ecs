package be.imgn.ecs.benchmarks.fieldkinds;

import be.imgn.ecs.benchmarks.components.MixedFieldsBaseline;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `fieldBaseline` of `MIXED`: the generated system's loop over a hand-written field implementation, loaded before
/// the call and written back after it.
final class FieldMixedBaseline extends GeneratedSystem {
    private final FieldHost host;
    private final int mixed;
    private final MixedFieldsBaseline c0 = new MixedFieldsBaseline();

    FieldMixedBaseline(SystemInfo info, FieldHost host, int mixed) {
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
                c0.load();
                host.update(c0, delta);
                c0.store();
            }
        }
    }
}
