package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// A lifetime `ObserverBenchmark` observes, in the field shape.
@Component
public class LifeFields {
    /// The tick the entity expires at.
    public int expires;

    /// The entity's scale.
    public float scale;
}
