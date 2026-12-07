package be.imgn.ecs.tests.templates.components;

import be.imgn.ecs.Component;

/// Where a spawned entity stands: an accessor component a template holds as a default and a recipe overwrites per
/// spawn.
@Component
public interface Station {

    /// Returns the x coordinate.
    ///
    /// @return the x coordinate
    float x();

    /// Sets the x coordinate.
    ///
    /// @param x the x coordinate
    void x(float x);

    /// Returns the y coordinate.
    ///
    /// @return the y coordinate
    float y();

    /// Sets the y coordinate.
    ///
    /// @param y the y coordinate
    void y(float y);
}
