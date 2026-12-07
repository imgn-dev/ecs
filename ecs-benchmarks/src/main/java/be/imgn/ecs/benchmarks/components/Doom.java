package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// The tick an entity of `RelationshipBenchmark` is destroyed at, 0 for never, in the accessor shape.
@Component
public interface Doom {
    /// Returns the tick.
    ///
    /// @return the tick
    int expires();

    /// Sets the tick.
    ///
    /// @param expires the tick
    void expires(int expires);
}
