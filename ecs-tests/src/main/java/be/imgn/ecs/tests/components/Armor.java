package be.imgn.ecs.tests.components;

import be.imgn.ecs.Component;

/// The armor of an entity in the observer tests, which some entities have and others lack: a field class.
@Component
public class Armor {
    /// The rating.
    public int rating;
}
