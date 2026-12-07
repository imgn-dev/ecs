package be.imgn.ecs.benchmarks.fieldkinds;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `idiomaticBaseline` of `WIDE`: only the read member's column and the written one are touched.
final class IdiomaticWideBaseline extends GeneratedSystem {
    /// The column of `f03` in `Wide`'s layout.
    private static final int READ = 3;

    private final int one;
    private final int wide;

    IdiomaticWideBaseline(SystemInfo info, int one, int wide) {
        super(info, Harness.NO_HOST);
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
            var values = table.floats(table.column(one));
            var read = table.floats(table.column(wide) + READ);
            for (int row = 0; row < n; row++) {
                values[row] += read[row];
            }
        }
    }
}
