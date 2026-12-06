package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// Hit points, in the accessor shape: `AspectFilterBenchmark`'s accessor-shape health.
@Component
public interface HealthPoints {
    /// Returns the hit points left.
    ///
    /// @return the hit points
    int points();

    /// Sets the hit points left.
    ///
    /// @param points the hit points
    void points(int points);
}
