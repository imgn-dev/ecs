package be.imgn.ecs.benchmarks.storeaccess;

import static be.imgn.ecs.benchmarks.storeaccess.AccessorHost.PULL;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.PositionFieldsBaseline;
import be.imgn.ecs.benchmarks.components.TargetFields;
import be.imgn.ecs.benchmarks.components.TargetFieldsBaseline;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `fieldBaseline`: the generated system's loop over hand-written field implementations, loaded before the call and
/// written back after it (`TargetFields` is read only), calling `follow` with a hand-written store.
final class FieldBaseline extends GeneratedSystem {
    private final int position;
    private final PositionFieldsBaseline c0 = new PositionFieldsBaseline();
    private final int target;
    private final TargetFieldsBaseline c1 = new TargetFieldsBaseline();
    private final PositionFields other = new PositionFields();
    private FieldStore store;

    FieldBaseline(SystemInfo info, int position, int target) {
        super(info, Harness.NO_HOST);
        this.position = position;
        this.target = target;
        store = new FieldStore(new Records(tables, 0), position);
    }

    /// Records the entities of the matched tables, once they exist.
    void index() {
        store = new FieldStore(new Records(tables, tableCount), position);
    }

    @Override
    public void run(float delta) {
        for (int t = 0, count = tableCount; t < count; t++) {
            var table = tables[t];
            int n = table.size();
            if (n == 0) {
                continue;
            }
            c0.attach(table, table.column(position));
            c1.attach(table, table.column(target));
            for (int row = 0; row < n; row++) {
                c0.row(row);
                c1.row(row);
                c0.load();
                c1.load();
                follow(c0, c1, store);
                c0.store();
            }
        }
    }

    // The host's follow, reading through the hand-written store.
    private void follow(PositionFields position, TargetFields target, FieldStore positions) {
        positions.read(target.entity, other);
        position.x += (other.x - position.x) * PULL;
        position.y += (other.y - position.y) * PULL;
    }
}
