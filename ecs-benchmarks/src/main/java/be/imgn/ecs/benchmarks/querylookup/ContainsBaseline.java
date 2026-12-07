package be.imgn.ecs.benchmarks.querylookup;

import be.imgn.ecs.benchmarks.components.PositionBaseline;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;
import org.jspecify.annotations.Nullable;

/// `accessorBaseline` of `contains` in the `PARAMETER` setting: the generated system's loop over a hand-written
/// accessor
/// implementation, calling the host's `containsByHand` over the hand-written query once per entity.
final class ContainsBaseline extends GeneratedSystem {
    private final LookupHost host;
    private final int position;
    private final PositionBaseline c0 = new PositionBaseline();
    private @Nullable Lookup matching;

    ContainsBaseline(SystemInfo info, LookupHost host, int position) {
        super(info, host);
        this.host = host;
        this.position = position;
    }

    void matching(Lookup matching) {
        this.matching = matching;
    }

    @Override
    public void run(float delta) {
        var matching = this.matching;
        if (matching == null) {
            throw new IllegalStateException("The hand-written query is not built");
        }
        for (int t = 0, count = tableCount; t < count; t++) {
            var table = tables[t];
            int n = table.size();
            if (n == 0) {
                continue;
            }
            c0.attach(table, table.column(position));
            for (int row = 0; row < n; row++) {
                c0.row(row);
                host.containsByHand(c0, matching);
            }
        }
    }
}
