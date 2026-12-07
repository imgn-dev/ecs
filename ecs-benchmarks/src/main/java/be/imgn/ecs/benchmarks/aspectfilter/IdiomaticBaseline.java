package be.imgn.ecs.benchmarks.aspectfilter;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `idiomaticBaseline`: `hurt` indexing the accessor shape's column directly, over the same matching tables.
final class IdiomaticBaseline extends GeneratedSystem {
    private final int health;

    IdiomaticBaseline(SystemInfo info, int health) {
        super(info, Harness.NO_HOST);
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
            var points = table.ints(table.column(health));
            for (int row = 0; row < n; row++) {
                points[row]--;
            }
        }
    }
}
