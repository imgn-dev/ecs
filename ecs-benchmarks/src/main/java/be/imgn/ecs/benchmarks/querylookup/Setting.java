package be.imgn.ecs.benchmarks.querylookup;

/// Where `QueryLookupBenchmark` calls the operation from.
public enum Setting {
    /// A `Query` parameter of a per-entity system, called once per entity: the run-flag check.
    PARAMETER,
    /// A query from `World.query`, called in a loop between ticks: the in-tick check.
    WORLD
}
