package be.imgn.ecs.benchmarks.storeaccess;

import static be.imgn.ecs.benchmarks.storeaccess.AccessorHost.PULL;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionBaseline;
import be.imgn.ecs.benchmarks.components.Target;
import be.imgn.ecs.benchmarks.components.TargetBaseline;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `accessorBaseline`: the generated system's loop over hand-written accessor implementations, calling `follow`
/// with a hand-written store.
final class AccessorBaseline extends GeneratedSystem {
    private final int position;
    private final PositionBaseline c0 = new PositionBaseline();
    private final int target;
    private final TargetBaseline c1 = new TargetBaseline();
    private final PositionBaseline other = new PositionBaseline();
    private AccessorStore store;

    AccessorBaseline(SystemInfo info, int position, int target) {
        super(info, Harness.NO_HOST);
        this.position = position;
        this.target = target;
        store = new AccessorStore(new Records(tables, 0), position);
    }

    /// Records the entities of the matched tables, once they exist.
    void index() {
        store = new AccessorStore(new Records(tables, tableCount), position);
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
                follow(c0, c1, store);
            }
        }
    }

    // The host's follow, reading through the hand-written store.
    private void follow(Position position, Target target, AccessorStore positions) {
        positions.read(target.entity(), other);
        position.x(position.x() + (other.x() - position.x()) * PULL);
        position.y(position.y() + (other.y() - position.y()) * PULL);
    }
}
