package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// A velocity `ChangeDetectionBenchmark`'s writers read, in the field shape.
@Component
public class DriftFields {
    /// The first coordinate.
    public float dx;

    /// The second coordinate.
    public float dy;
}
