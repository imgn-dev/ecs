package be.imgn.ecs.tests.components;

import be.imgn.ecs.Component;

/// A portal entities arrive through: an accessor interface.
@Component
public interface Portal {

    /// Returns the abscissa arrivals appear at.
    ///
    /// @return the abscissa
    float x();

    /// Sets the abscissa arrivals appear at.
    ///
    /// @param x the abscissa
    void x(float x);

    /// Returns the ordinate arrivals appear at.
    ///
    /// @return the ordinate
    float y();

    /// Sets the ordinate arrivals appear at.
    ///
    /// @param y the ordinate
    void y(float y);
}
