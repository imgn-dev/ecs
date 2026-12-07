package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// Hit points whose changes `ChangeDetectionBenchmark` tracks, in the accessor shape.
@Component
public interface Vitality {
    /// Returns the hit points.
    ///
    /// @return the hit points
    int points();

    /// Sets the hit points.
    ///
    /// @param points the hit points
    void points(int points);
}
