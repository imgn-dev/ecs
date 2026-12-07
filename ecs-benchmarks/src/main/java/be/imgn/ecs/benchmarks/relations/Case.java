package be.imgn.ecs.benchmarks.relations;

/// The cases of `RelationshipBenchmark`, each with its number of entities per shape.
public enum Case {
    /// `propagate` over a forest of 100 roots with fan-out 8.
    WALK_100K(100_000),
    /// `propagate` over a forest of 1,000 roots with fan-out 8.
    WALK_1M(1_000_000),
    /// W1's per-entity iteration with `@Read ChildOf` over the 100k forest.
    ITERATE_100K(100_000),
    /// W1's per-entity iteration with `@Read ChildOf` over the 1M forest.
    ITERATE_1M(1_000_000),
    /// 1 % of the 100k forest re-targeted per tick through `Commands`.
    REPARENT(100_000),
    /// 10 subtrees of 100 destroyed per tick (`ChildOf`'s `DESTROY_SOURCE` cascade) and as many created.
    DESTROY_AND_RESPAWN(100_000),
    /// The same with `Bound`, a `REMOVE` relationship: the sources lose it, and are destroyed the next tick.
    DESTROY_WITH_REMOVE(100_000),
    /// `world.destroy` of a 100-entity subtree and its respawn through `World`, between ticks.
    DESTROY_BETWEEN_TICKS(10_000);

    private static final int PER_ROOT = 1_000;

    private final int entities;

    Case(int entities) {
        this.entities = entities;
    }

    int entities() {
        return entities;
    }

    /// The forest's number of roots: one per 1,000 entities.
    int roots() {
        return entities / PER_ROOT;
    }
}
