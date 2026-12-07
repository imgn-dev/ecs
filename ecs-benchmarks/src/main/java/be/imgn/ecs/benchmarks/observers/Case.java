package be.imgn.ecs.benchmarks.observers;

/// The cases of `ObserverBenchmark`.
public enum Case {
    /// 1 % of 100k entities destroyed and recreated per tick through `Commands`, under `@OnAdd` and `@OnDestroy`
    /// observers.
    CHURN_OBSERVED,
    /// The same churn over components no observer observes, against the same churn in an engine without observers.
    CHURN_UNOBSERVED,
    /// Loop code creating, filling and destroying 1k entities through `World` and its stores, under `@OnCreate`.
    BETWEEN_TICKS,
    /// `CHURN_OBSERVED` with every expiring entity linked to a companion an `@OnDestroy` observer destroys, in a second
    /// pass of the flush.
    CASCADE
}
