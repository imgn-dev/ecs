package be.imgn.ecs.tests.parallel.components;

import be.imgn.ecs.Component;

/// A unit of work the `@Parallel` systems of the parallelism tests split into chunks.
@Component
public interface Grain {

    /// Returns the value.
    ///
    /// @return the value
    int value();

    /// Sets the value.
    ///
    /// @param value the value
    void value(int value);
}
