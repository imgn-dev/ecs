package be.imgn.ecs.systems;

import be.imgn.ecs.components.Position;
import be.imgn.ecs.components.Velocity;

/// A host with an accessor system.
public final class Movement {
    void move(Position position, Velocity velocity, float delta) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }
}
