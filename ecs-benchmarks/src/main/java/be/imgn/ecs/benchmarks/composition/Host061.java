package be.imgn.ecs.benchmarks.composition;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Read;
import be.imgn.ecs.benchmarks.components.Health;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.Velocity;

/// Host 061 of `CompositionBenchmark`: three systems over the benchmarks' components.
final class Host061 {

    @Composed
    void move(Position position, @Read Velocity velocity, @Delta float delta) {
        position.x(position.x() + velocity.dx() * delta);
    }

    @Composed
    void drag(Velocity velocity) {
        velocity.dx(-velocity.dx());
    }

    @Composed
    void heal(Health health) {
        health.points++;
    }
}
