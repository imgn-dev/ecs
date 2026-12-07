package be.imgn.ecs.tests.components;

import be.imgn.ecs.Component;

/// The vitality of an entity in the observer tests, which observe it as the milestone's examples observe `Health`:
/// a field class.
@Component
public class Vitality {
    /// The points left.
    public int points;
}
