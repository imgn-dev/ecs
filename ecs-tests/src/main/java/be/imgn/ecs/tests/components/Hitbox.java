package be.imgn.ecs.tests.components;

import be.imgn.ecs.Component;

/// The reach of an entity's hits around its position: an accessor interface.
@Component
public interface Hitbox {

    /// Returns the radius.
    ///
    /// @return the radius
    float radius();

    /// Sets the radius.
    ///
    /// @param radius the radius
    void radius(float radius);
}
