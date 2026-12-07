package be.imgn.ecs.benchmarks.changes;

/// The cases of `ChangeDetectionBenchmark`, each with its number of entities per shape.
public enum Case {
    /// `move` writing a tracked `Spot`, 100k entities.
    WRITE_TRACKED_100K(100_000),
    /// `move` writing a tracked `Spot`, 1M entities.
    WRITE_TRACKED_1M(1_000_000),
    /// `move` writing an untracked `Glide`, 100k entities: the denominator of the cost of tracking.
    WRITE_UNTRACKED_100K(100_000),
    /// `move` writing an untracked `Glide`, 1M entities.
    WRITE_UNTRACKED_1M(1_000_000),
    /// 1 % of 1M rows in 64 tables written, spread evenly, then the `@Changed` reader.
    CHANGED_SPARSE(1_000_000),
    /// 1 % of 1M rows gaining the tracked tag `Fresh` (and losing it the next tick), then the `@Added` reader.
    ADDED_SPARSE(1_000_000),
    /// 1 % of 1M rows written, all in 2 of the 64 tables, then the `@Changed` reader.
    CHANGED_CLUSTERED(1_000_000),
    /// `CHANGED_SPARSE`'s writes, read by a no-entity system through a `@Changed` query, cursor and store.
    CHANGED_QUERY(1_000_000),
    /// A no-entity system writing `Vitality` of 100k entities, in random order, through its store.
    STORE_WRITE_TRACKED(100_000),
    /// Nothing changed: the `@Changed` reader against the unfiltered reader of the same 1M entities.
    CHANGED_NONE(1_000_000);

    private final int entities;

    Case(int entities) {
        this.entities = entities;
    }

    int entities() {
        return entities;
    }
}
