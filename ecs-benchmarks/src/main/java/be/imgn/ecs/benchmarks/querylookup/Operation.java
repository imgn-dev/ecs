package be.imgn.ecs.benchmarks.querylookup;

/// The query operation `QueryLookupBenchmark` measures.
public enum Operation {
    /// `count()`: the sum of the matching tables' sizes.
    COUNT,
    /// `contains(entity)` on random live handles: the handle decoded, its record looked up, its table's flag read.
    CONTAINS
}
