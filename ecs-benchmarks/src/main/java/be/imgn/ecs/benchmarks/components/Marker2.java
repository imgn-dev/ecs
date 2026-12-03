package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// A one-`byte` marker component, which splits entities into tables.
@Component
public interface Marker2 {
    /// Returns the value.
    ///
    /// @return the value
    byte value();

    /// Sets the value.
    ///
    /// @param value the value
    void value(byte value);
}
