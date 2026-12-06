package be.imgn.ecs.benchmarks.querylookup;

import be.imgn.ecs.Query;
import be.imgn.ecs.Read;
import be.imgn.ecs.With;
import be.imgn.ecs.benchmarks.components.Marker5;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The host of `QueryLookupBenchmark`'s systems, and of the same methods over the hand-written query for the
/// baselines. A singleton, so the benchmark hands it the handles and reads its total.
@Singleton
final class LookupHost {
    private long[] handles = {0L};
    private int next;
    private long total;

    @Inject
    LookupHost() {}

    void handles(long[] handles) {
        this.handles = handles;
    }

    long total() {
        return total;
    }

    @LookupCount
    void count(@Read Position position, @With({Position.class, Marker5.class}) Query matching) {
        total += matching.count();
    }

    @LookupContains
    void contains(@Read Position position, @With({Position.class, Marker5.class}) Query matching) {
        if (matching.contains(nextHandle())) {
            total++;
        }
    }

    /// `count` over the hand-written query.
    void countByHand(Position position, Lookup matching) {
        total += matching.count();
    }

    /// `contains` over the hand-written query.
    void containsByHand(Position position, Lookup matching) {
        if (matching.contains(nextHandle())) {
            total++;
        }
    }

    // The handles in turn, starting over after the last.
    private long nextHandle() {
        var handle = handles[next];
        if (++next == handles.length) {
            next = 0;
        }
        return handle;
    }
}
