package be.imgn.ecs.tests.components;

import be.imgn.ecs.Component;

/// A place in the plane in the observer tests, as the milestone's examples use `Position`: an accessor interface.
@Component
public interface Locus {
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
