package be.imgn.ecs.benchmarks.querylookup;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;
import org.jspecify.annotations.Nullable;

/// `idiomaticBaseline`: the operation once per entity, from a loop over the entities' tables indexing the
/// hand-written query's arrays directly.
final class IdiomaticBaseline extends GeneratedSystem {
    private @Nullable Lookup matching;
    private Operation operation = Operation.COUNT;
    private long[] handles = {0L};
    private int next;
    private long total;

    IdiomaticBaseline(SystemInfo info) {
        super(info, Harness.NO_HOST);
    }

    void set(Lookup matching, Operation operation, long[] handles) {
        this.matching = matching;
        this.operation = operation;
        this.handles = handles;
    }

    long total() {
        return total;
    }

    @Override
    public void run(float delta) {
        var matching = this.matching;
        if (matching == null) {
            throw new IllegalStateException("The hand-written query is not built");
        }
        if (operation == Operation.COUNT) {
            count(matching);
        } else {
            contains(matching);
        }
    }

    private void count(Lookup matching) {
        var total = this.total;
        var tables = matching.matching();
        var tableCount = matching.matchingCount();
        for (int t = 0, count = this.tableCount; t < count; t++) {
            int n = this.tables[t].size();
            for (int row = 0; row < n; row++) {
                var sum = 0;
                for (var m = 0; m < tableCount; m++) {
                    sum += tables[m].size();
                }
                total += sum;
            }
        }
        this.total = total;
    }

    private void contains(Lookup matching) {
        var total = this.total;
        var handles = this.handles;
        var next = this.next;
        var generations = matching.generations();
        var tableIds = matching.tables();
        var issued = matching.issued();
        var matches = matching.matches();
        for (int t = 0, count = tableCount; t < count; t++) {
            int n = tables[t].size();
            for (int row = 0; row < n; row++) {
                var entity = handles[next];
                if (++next == handles.length) {
                    next = 0;
                }
                var index = (int) entity;
                if (entity >= 0
                        && index < issued
                        && tableIds[index] >= 0
                        && generations[index] == (int) (entity >>> Integer.SIZE)
                        && matches[tableIds[index]]) {
                    total++;
                }
            }
        }
        this.next = next;
        this.total = total;
    }
}
