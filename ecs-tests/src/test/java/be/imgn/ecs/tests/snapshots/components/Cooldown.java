package be.imgn.ecs.tests.snapshots.components;

import be.imgn.ecs.Component;

/// A field class whose `transient` field keeps a value of its own in a row a load reuses.
@Component
public class Cooldown {
    /// The ticks left.
    public int left;
    /// Left out of snapshots: a loaded row holds the initializer's value.
    public transient int cached = 3;
}
