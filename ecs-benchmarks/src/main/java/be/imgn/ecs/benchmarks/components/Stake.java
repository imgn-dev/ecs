package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// `TemplateBenchmark`'s tracked position: its ordinate is the tick the entity was spawned at, in the accessor shape.
@Component
public interface Stake {
    /// Returns the first coordinate.
    ///
    /// @return the first coordinate
    float x();

    /// Sets the first coordinate.
    ///
    /// @param x the first coordinate
    void x(float x);

    /// Returns the second coordinate.
    ///
    /// @return the second coordinate
    float y();

    /// Sets the second coordinate.
    ///
    /// @param y the second coordinate
    void y(float y);
}
