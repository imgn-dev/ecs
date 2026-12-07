package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// A position whose changes `ChangeDetectionBenchmark` tracks, in the field shape.
@Component
public class SpotFields {
    /// The first coordinate.
    public float x;

    /// The second coordinate.
    public float y;
}
