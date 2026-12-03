package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// Another entity's handle, in the accessor shape; `0L` for none.
@Component
public interface Target {
    /// Returns the target's handle.
    ///
    /// @return the target's handle, or `0L`
    long entity();

    /// Sets the target's handle.
    ///
    /// @param entity the target's handle, or `0L`
    void entity(long entity);
}
