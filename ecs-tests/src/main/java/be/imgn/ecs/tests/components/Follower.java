package be.imgn.ecs.tests.components;

import be.imgn.ecs.Component;

/// A point eased towards an entity's position, lagging behind it.
@Component
public class Follower {

    /// The abscissa.
    public float x;

    /// The ordinate.
    public float y;

    /// The share of the distance left behind at each step, from 0 to 1.
    public float lag;
}
