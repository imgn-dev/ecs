package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// A position relative to the parent, `RelationshipBenchmark`'s, in the field shape.
@Component
public class LocalFields {
    /// The abscissa.
    public float x;

    /// The ordinate.
    public float y;
}
