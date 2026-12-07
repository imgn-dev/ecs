package be.imgn.ecs.benchmarks.interval;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Interval;
import be.imgn.ecs.Read;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.VelocityFields;

/// The field-shape host: W1's `move`, every [IntervalSystemBenchmark#INTERVAL].
final class FieldHost {

    @IntervalField
    @Interval(IntervalSystemBenchmark.INTERVAL)
    void move(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        position.x += velocity.dx * delta;
        position.y += velocity.dy * delta;
    }
}
