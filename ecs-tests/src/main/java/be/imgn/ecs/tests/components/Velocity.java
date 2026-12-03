package be.imgn.ecs.tests.components;

import be.imgn.ecs.Component;

/// A velocity in the plane: an accessor interface.
@Component
public interface Velocity {

    /// Returns the velocity along the abscissa.
    ///
    /// @return the velocity along the abscissa
    float dx();

    /// Sets the velocity along the abscissa.
    ///
    /// @param dx the velocity along the abscissa
    void dx(float dx);

    /// Returns the velocity along the ordinate.
    ///
    /// @return the velocity along the ordinate
    float dy();

    /// Sets the velocity along the ordinate.
    ///
    /// @param dy the velocity along the ordinate
    void dy(float dy);
}
