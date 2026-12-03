package be.imgn.ecs.benchmarks.build.components;

import be.imgn.ecs.Component;

/// A velocity, in the accessor shape.
@Component
public interface Velocity {
    /// Returns the abscissa per second.
    ///
    /// @return the abscissa per second
    float dx();

    /// Sets the abscissa per second.
    ///
    /// @param dx the abscissa per second
    void dx(float dx);

    /// Returns the ordinate per second.
    ///
    /// @return the ordinate per second
    float dy();

    /// Sets the ordinate per second.
    ///
    /// @param dy the ordinate per second
    void dy(float dy);
}
