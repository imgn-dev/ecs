package be.imgn.ecs.tests;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Read;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Velocity;
import org.jspecify.annotations.Nullable;

/// The milestone's optional component: entities drift by their velocity, if they have one.
public final class Drift {

    @Drifting
    void drift(Position position, @Nullable @Read Velocity velocity, @Delta float delta) {
        if (velocity != null) {
            position.x(position.x() + velocity.dx() * delta);
            position.y(position.y() + velocity.dy() * delta);
        }
    }
}
