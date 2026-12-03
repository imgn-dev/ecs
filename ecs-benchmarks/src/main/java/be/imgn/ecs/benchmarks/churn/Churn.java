package be.imgn.ecs.benchmarks.churn;

import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.Movers;
import be.imgn.ecs.benchmarks.components.Enemy;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.Velocity;

/// The operations of `WorldChurnBenchmark`: each destroys the oldest entity, creates one and adds a `Position`, a
/// `Velocity` and the `Enemy` tag to it, from values made once, so the entity count stays constant; one through the
/// world's generic calls, the other through its stores.
final class Churn {
    private final World world;
    private final Store<Position> positions;
    private final Store<Velocity> velocities;
    private final Store<Enemy> enemies;
    private final Position position;
    private final Velocity velocity;
    private final long[] entities;
    private int oldest;

    /// Creates `count` entities with `Position`, `Velocity` and `Enemy`.
    Churn(World world, int count) {
        this.world = world;
        positions = world.store(Position.class);
        velocities = world.store(Velocity.class);
        enemies = world.store(Enemy.class);
        position = world.newValue(Position.class);
        velocity = world.newValue(Velocity.class);
        entities = new long[count];
        var movers = new Movers(world);
        for (var i = 0; i < count; i++) {
            entities[i] = movers.accessor(i);
            world.add(entities[i], Enemy.class);
        }
    }

    /// One operation through `world.add`, the tag by its class.
    void generic() {
        world.destroy(entities[oldest]);
        var entity = world.create();
        world.add(entity, position);
        world.add(entity, velocity);
        world.add(entity, Enemy.class);
        next(entity);
    }

    /// One operation through the world's stores.
    void typed() {
        world.destroy(entities[oldest]);
        var entity = world.create();
        positions.add(entity, position);
        velocities.add(entity, velocity);
        enemies.add(entity);
        next(entity);
    }

    private void next(long entity) {
        entities[oldest] = entity;
        oldest = oldest + 1 == entities.length ? 0 : oldest + 1;
    }
}
