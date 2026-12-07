package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// A position `ChangeDetectionBenchmark` never tracks, `Spot`'s twin, in the accessor shape.
@Component
public interface Glide {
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
