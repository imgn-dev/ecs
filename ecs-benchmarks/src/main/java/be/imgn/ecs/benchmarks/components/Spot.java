package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// A position whose changes `ChangeDetectionBenchmark` tracks, in the accessor shape.
@Component
public interface Spot {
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
