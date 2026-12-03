package be.imgn.ecs.benchmarks.commands;

/// The churn rates of `CommandsBenchmark`: the range its hit points are spread over, and reset to the top of, so
/// one entity in `top` runs out of them, and is respawned, per tick.
public enum Workload {
    /// Hit points over 1–100: 1 % of the entities respawned per tick.
    ONE_PERCENT(100),
    /// Hit points over 1–10: 10 % of the entities respawned per tick.
    TEN_PERCENT(10);

    private final int top;

    Workload(int top) {
        this.top = top;
    }

    /// The top of the range, which a respawned entity starts with.
    int top() {
        return top;
    }
}
