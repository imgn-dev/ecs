package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// A one-member component, written by the `WIDE` workload, in the accessor shape.
@Component
public interface One {
    /// Returns the value.
    ///
    /// @return the value
    float value();

    /// Sets the value.
    ///
    /// @param value the value
    void value(float value);
}
