package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// A position no observer observes, `Mote`'s twin, in the accessor shape.
@Component
public interface Speck {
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
