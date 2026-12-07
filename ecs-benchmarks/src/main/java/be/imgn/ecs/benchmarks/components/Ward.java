package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// `TemplateBenchmark`'s observed hit points, in the accessor shape.
@Component
public interface Ward {
    /// Returns the hit points.
    ///
    /// @return the hit points
    int points();

    /// Sets the hit points.
    ///
    /// @param points the hit points
    void points(int points);
}
