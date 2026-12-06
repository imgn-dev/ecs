package be.imgn.ecs.benchmarks.query;

/// `QueryBenchmark`'s access pattern.
public enum Pattern {
    /// A per-entity system over the bodies, each call scanning every body through the query: one read per scanned
    /// row, every read in the table of the read before it except at a table switch.
    SCAN,
    /// A per-entity system matching one entity, running two nested cursors over the bodies and reading both rows:
    /// three quarters of the reads follow a read in another table.
    PAIRS
}
