package be.imgn.ecs.benchmarks.querylookup;

import be.imgn.ecs.Query;

/// The `WORLD` setting: a query from `World.query` called once per handle between ticks, and the same loop over the
/// hand-written query.
final class WorldLoops {
    private final Query query;
    private final Lookup lookup;
    private final long[] handles;
    private long total;

    WorldLoops(Query query, Lookup lookup, long[] handles) {
        this.query = query;
        this.lookup = lookup;
        this.handles = handles;
    }

    long total() {
        return total;
    }

    void count() {
        var total = this.total;
        for (var i = 0; i < handles.length; i++) {
            total += query.count();
        }
        this.total = total;
    }

    void countBaseline() {
        var total = this.total;
        for (var i = 0; i < handles.length; i++) {
            total += lookup.count();
        }
        this.total = total;
    }

    void contains() {
        var total = this.total;
        for (var handle : handles) {
            if (query.contains(handle)) {
                total++;
            }
        }
        this.total = total;
    }

    void containsBaseline() {
        var total = this.total;
        for (var handle : handles) {
            if (lookup.contains(handle)) {
                total++;
            }
        }
        this.total = total;
    }
}
