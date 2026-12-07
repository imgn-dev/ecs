package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// The tick an entity of `RelationshipBenchmark` is destroyed at, 0 for never, in the field shape.
@Component
public class DoomFields {
    /// The tick.
    public int expires;
}
