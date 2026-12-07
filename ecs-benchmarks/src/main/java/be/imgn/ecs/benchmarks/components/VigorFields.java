package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// A lifetime no observer observes, `Life`'s twin, in the field shape.
@Component
public class VigorFields {
    /// The tick the entity expires at.
    public int expires;

    /// The entity's scale.
    public float scale;
}
