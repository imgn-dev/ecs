package be.imgn.ecs.tests.components;

import be.imgn.ecs.Component;

/// The position of an entity before the last update tick, which a render interpolates from.
@Component
public class Previous {
    /// The abscissa.
    public float x;
    /// The ordinate.
    public float y;
}
