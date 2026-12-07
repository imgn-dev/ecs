package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// `TemplateBenchmark`'s velocity, in the accessor shape.
@Component
public interface Pace {
    /// Returns the first coordinate.
    ///
    /// @return the first coordinate
    float dx();

    /// Sets the first coordinate.
    ///
    /// @param dx the first coordinate
    void dx(float dx);

    /// Returns the second coordinate.
    ///
    /// @return the second coordinate
    float dy();

    /// Sets the second coordinate.
    ///
    /// @param dy the second coordinate
    void dy(float dy);
}
