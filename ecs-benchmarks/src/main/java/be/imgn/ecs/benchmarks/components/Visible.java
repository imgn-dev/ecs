package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// Whether an entity is in the camera's view, in the accessor shape.
@Component
public interface Visible {
    /// Returns whether the entity is visible.
    ///
    /// @return whether the entity is visible
    boolean visible();

    /// Sets whether the entity is visible.
    ///
    /// @param visible whether the entity is visible
    void visible(boolean visible);
}
