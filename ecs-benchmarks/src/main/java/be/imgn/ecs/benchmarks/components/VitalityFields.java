package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// Hit points whose changes `ChangeDetectionBenchmark` tracks, in the field shape.
@Component
public class VitalityFields {
    /// The hit points.
    public int points;
}
