package be.imgn.ecs.benchmarks.activation;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Read;
import be.imgn.ecs.Standalone;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.Velocity;

/// The accessor-shape host of `SystemTickBenchmark`: W1's `move` as a standalone system and in a group.
final class TickAccessorHost {

    @Standalone
    void standalone(Position position, @Read Velocity velocity, @Delta float delta) {
        AccessorHost.move(position, velocity, delta);
    }

    @TickGroup
    void grouped(Position position, @Read Velocity velocity, @Delta float delta) {
        AccessorHost.move(position, velocity, delta);
    }
}
