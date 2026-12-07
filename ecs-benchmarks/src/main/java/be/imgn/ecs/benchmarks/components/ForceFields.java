package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// The field a particle of `parallelHeavy` is in, read only, in the field shape.
@Component
public class ForceFields {
    /// The factor.
    public float a;
    /// The offset per second.
    public float b;

    /// Creates a component; the world creates its own.
    public ForceFields() {}
}
