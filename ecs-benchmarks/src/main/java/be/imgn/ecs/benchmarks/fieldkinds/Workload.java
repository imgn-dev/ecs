package be.imgn.ecs.benchmarks.fieldkinds;

/// The workloads of `FieldKindsBenchmark`.
public enum Workload {
    /// One member of each primitive type, an enum and a `String`: the numbers updated, the references unchanged.
    MIXED,
    /// One member of a sixteen-member `@Read` component added to a one-member component (the spike's W2).
    WIDE
}
