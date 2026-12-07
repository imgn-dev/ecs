package be.imgn.ecs.tests.components;

import be.imgn.ecs.Component;

/// How far an entity aims, and how long until it can fire again.
@Component
public class Targeting {

    /// The distance it aims at.
    public float range;

    /// The time until it can fire again.
    public float cooldown;
}
