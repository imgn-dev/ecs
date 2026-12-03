package be.imgn.ecs.benchmarks.build;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Read;
import be.imgn.ecs.benchmarks.build.components.Position;
import be.imgn.ecs.benchmarks.build.components.Velocity;

/// The milestone's `move`.
final class Movement {

    @Simulation
    void move(Position position, @Read Velocity velocity, @Delta float delta) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }
}
