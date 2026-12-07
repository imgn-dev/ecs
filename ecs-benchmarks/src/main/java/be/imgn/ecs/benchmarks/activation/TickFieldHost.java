package be.imgn.ecs.benchmarks.activation;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Read;
import be.imgn.ecs.Standalone;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.VelocityFields;

/// The field-shape host of `SystemTickBenchmark`: W1's `move` as a standalone system and in a group.
final class TickFieldHost {

    @Standalone
    void standalone(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        FieldHost.move(position, velocity, delta);
    }

    @TickGroup
    void grouped(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        FieldHost.move(position, velocity, delta);
    }
}
