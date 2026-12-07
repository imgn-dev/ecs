package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// Whether an entity is in the camera's view, in the field shape.
@Component
public class VisibleFields {
    /// Whether the entity is visible.
    public boolean visible;
}
