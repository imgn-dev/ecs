package be.imgn.ecs.benchmarks.churn;

import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.Movers;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.Velocity;

/// One operation of `WorldChurnBenchmark`: destroys the oldest entity, creates one and adds a `Position` and a
/// `Velocity` to it, from values made once, so the entity count stays constant.
final class Churn implements Runnable {
    private final World world;
    private final Position position;
    private final Velocity velocity;
    private final long[] entities;
    private int oldest;

    /// Creates `count` entities with `Position` and `Velocity`.
    Churn(World world, int count) {
        this.world = world;
        position = world.newValue(Position.class);
        velocity = world.newValue(Velocity.class);
        entities = new long[count];
        var movers = new Movers(world);
        for (var i = 0; i < count; i++) {
            entities[i] = movers.accessor(i);
        }
    }

    @Override
    public void run() {
        world.destroy(entities[oldest]);
        var entity = world.create();
        world.add(entity, position);
        world.add(entity, velocity);
        entities[oldest] = entity;
        oldest = oldest + 1 == entities.length ? 0 : oldest + 1;
    }
}
