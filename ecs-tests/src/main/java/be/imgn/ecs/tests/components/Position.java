package be.imgn.ecs.tests.components;

import be.imgn.ecs.Component;

/// A position in the plane: an accessor interface.
@Component
public interface Position {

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
