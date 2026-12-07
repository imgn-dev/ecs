package be.imgn.ecs.benchmarks.entityid;

import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.components.TargetFieldsBaseline;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `fieldBaseline`: the generated system's loop over a hand-written field implementation, loaded before the call
/// and written back after it, with the table's entities column and the engine's `World`.
final class FieldBaseline extends GeneratedSystem {
    private final FieldHost host;
    private final World world;
    private final int target;
    private final TargetFieldsBaseline c0 = new TargetFieldsBaseline();

    FieldBaseline(SystemInfo info, FieldHost host, World world, int target) {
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
                c0.load();
                host.forget(c0, entities[row], world);
                c0.store();
            }
        }
    }
}
