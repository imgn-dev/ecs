package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// A position `ObserverBenchmark` observes, in the accessor shape.
@Component
public interface Mote {
    /// Returns the abscissa.
    ///
    /// @return the abscissa
    float x();

    /// Sets the abscissa.
    ///
    /// @param x the abscissa
    void x(float x);

    /// Returns the ordinate.
    ///
    /// @return the ordinate
    float y();

    /// Sets the ordinate.
    ///
    /// @param y the ordinate
    void y(float y);
}
