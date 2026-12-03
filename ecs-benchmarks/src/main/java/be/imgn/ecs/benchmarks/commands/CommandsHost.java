package be.imgn.ecs.benchmarks.commands;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Delta;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.components.Enemy;
import be.imgn.ecs.benchmarks.components.Health;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.Velocity;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The host of `CommandsBenchmark`'s systems, in the order they run: W1's `move`, then the milestone's `decay` and
/// `respawn`. A singleton, so the benchmark sets the top of the workload's range on the instance the systems call.
@Singleton
final class CommandsHost {
    static final float SLOW = 0.5f;

    private final Position position;
    private final Velocity velocity;
    private final Health health = new Health();
    private int top = Workload.ONE_PERCENT.top();

    @Inject
    CommandsHost(World world) {
        position = world.newValue(Position.class);
        velocity = world.newValue(Velocity.class);
    }

    /// Sets the hit points a respawned entity starts with.
    void top(int top) {
        this.top = top;
    }

    @CommandsLibrary
    void move(Position position, @Read Velocity velocity, @Delta float delta) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }

    @CommandsLibrary
    void decay(Health health) {
        health.points--;
    }

    // Velocity is added too, unlike the milestone's two adds: without it, the respawned entities would leave move's
    // tables, and the workload would decay into one where move iterates nothing.
    @CommandsLibrary
    void respawn(
            @Read Health current,
            @EntityId long entity,
            Commands commands,
            Store<Position> positions,
            Store<Velocity> velocities,
            Store<Health> healths,
            Store<Enemy> enemies) {
        if (current.points <= 0) {
            commands.destroy(entity);
            var fresh = commands.create();
            position.x(0);
            position.y(0);
            velocity.dx(1);
            velocity.dy(SLOW);
            health.points = top;
            positions.add(commands, fresh, position);
            velocities.add(commands, fresh, velocity);
            healths.add(commands, fresh, health);
            enemies.add(commands, fresh);
        }
    }
}
