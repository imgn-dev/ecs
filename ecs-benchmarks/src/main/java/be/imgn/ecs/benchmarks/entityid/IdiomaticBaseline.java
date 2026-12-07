package be.imgn.ecs.benchmarks.entityid;

import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `idiomaticBaseline`: `forget` indexing the accessor shape's column and the entities column directly, with the
/// engine's `World`.
final class IdiomaticBaseline extends GeneratedSystem {
    private final World world;
    private final int target;

    IdiomaticBaseline(SystemInfo info, World world, int target) {
        super(info, Harness.NO_HOST);
        this.world = world;
        this.target = target;
    }

    @Override
    public void run(float delta) {
        for (int t = 0, count = tableCount; t < count; t++) {
            var table = tables[t];
            int n = table.size();
            if (n == 0) {
                continue;
            }
            var targets = table.longs(table.column(target));
            var entities = table.entities();
            for (int row = 0; row < n; row++) {
                var entity = targets[row];
                if (entity == entities[row] || !world.isAlive(entity)) {
                    targets[row] = 0L;
                }
            }
        }
    }
}
