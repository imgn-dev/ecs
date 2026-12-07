package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// `TemplateBenchmark`'s position: its ordinate is the tick the entity was spawned at, in the field shape.
@Component
public class PlaceFields {
    /// The first coordinate.
    public float x;

    /// The second coordinate.
    public float y;
}
