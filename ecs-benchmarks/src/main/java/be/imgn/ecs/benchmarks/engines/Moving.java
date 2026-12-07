package be.imgn.ecs.benchmarks.engines;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Read;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.Velocity;
import be.imgn.ecs.benchmarks.components.VelocityFields;

/// `SeveralEnginesBenchmark`'s systems: milestone 1's `move` in each shape.
final class Moving {

    @SeveralAccessor
    void move(Position position, @Read Velocity velocity, @Delta float delta) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }

    @SeveralField
    void moveFields(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        position.x += velocity.dx * delta;
        position.y += velocity.dy * delta;
    }
}
