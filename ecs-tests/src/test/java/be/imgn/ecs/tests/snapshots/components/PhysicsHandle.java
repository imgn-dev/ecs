package be.imgn.ecs.tests.snapshots.components;

import be.imgn.ecs.Component;
import org.jspecify.annotations.Nullable;

/// The milestone's physics handle: left out of snapshots, rebuilt after loading.
@Component(serialized = false)
public class PhysicsHandle {
    /// The body.
    public @Nullable RigidBody body;
}
