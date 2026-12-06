package be.imgn.ecs.tests;

import be.imgn.ecs.Read;
import be.imgn.ecs.tests.components.Brain;
import be.imgn.ecs.tests.components.Health;
import be.imgn.ecs.tests.components.Velocity;
import org.jspecify.annotations.Nullable;

/// Writes optional components of both shapes, a field class and an accessor interface, where the entity has them.
public final class Tender {

    @Tending
    void tend(@Read Brain brain, @Nullable Health health, @Nullable Velocity velocity) {
        if (health != null) {
            health.points += brain.state;
        }
        if (velocity != null) {
            velocity.dx(velocity.dx() + brain.state);
        }
    }
}
