package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// A velocity, in the field shape.
@Component
public class VelocityFields {
    /// The abscissa per second.
    public float dx;

    /// The ordinate per second.
    public float dy;
}
