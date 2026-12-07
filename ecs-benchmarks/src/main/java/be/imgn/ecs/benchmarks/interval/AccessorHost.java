package be.imgn.ecs.benchmarks.interval;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Interval;
import be.imgn.ecs.Read;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.Velocity;

/// The accessor-shape host: W1's `move`, every [IntervalSystemBenchmark#INTERVAL].
final class AccessorHost {

    @IntervalAccessor
    @Interval(IntervalSystemBenchmark.INTERVAL)
    void move(Position position, @Read Velocity velocity, @Delta float delta) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }
}
