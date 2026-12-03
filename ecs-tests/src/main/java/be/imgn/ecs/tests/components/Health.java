package be.imgn.ecs.tests.components;

import be.imgn.ecs.Component;

/// The health an entity has left: a field class.
@Component
public class Health {

    /// The points left; the entity is spent at zero.
    public int points;
}
