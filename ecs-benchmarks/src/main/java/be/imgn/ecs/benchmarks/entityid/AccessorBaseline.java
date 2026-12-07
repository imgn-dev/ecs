package be.imgn.ecs.benchmarks.entityid;

import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.components.TargetBaseline;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `accessorBaseline`: the generated system's loop over a hand-written accessor implementation, the table's
/// entities column and the engine's `World`.
final class AccessorBaseline extends GeneratedSystem {
    private final AccessorHost host;
    private final World world;
    private final int target;
    private final TargetBaseline c0 = new TargetBaseline();

    AccessorBaseline(SystemInfo info, AccessorHost host, World world, int target) {
        super(info, host);
        this.host = host;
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
            c0.attach(table, table.column(target));
            long[] entities = table.entities();
            for (int row = 0; row < n; row++) {
                c0.row(row);
                host.forget(c0, entities[row], world);
            }
        }
    }
}
