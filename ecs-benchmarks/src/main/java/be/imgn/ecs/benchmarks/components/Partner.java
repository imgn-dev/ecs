package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.EntityRef;

/// A link to a companion entity, which `ObserverBenchmark`'s cascade destroys with its owner, in the accessor shape.
@Component
public interface Partner {
    /// Returns the companion.
    ///
    /// @return the companion's handle
    @EntityRef
    long other();

    /// Sets the companion.
    ///
    /// @param other the companion's handle
    void other(long other);
}
