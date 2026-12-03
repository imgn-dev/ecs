package be.imgn.ecs.tests;

import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Enemy;
import be.imgn.ecs.tests.components.Health;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Simulation;
import be.imgn.inject.Inject;

/// The milestone's respawn: a spent entity is destroyed and an enemy is recorded in its place, its provisional
/// handle used again in the same buffer for its components.
public final class Respawn {

    /// The health a respawned entity starts with.
    static final int FULL = 100;

    // Reused for every add: the store copies the values into the buffer when it records.
    private final Position position;
    private final Health health = new Health();

    @Inject
    public Respawn(World world) {
        position = world.newValue(Position.class);
    }

    @Simulation
    void respawn(
            @Read Health current,
            @EntityId long entity,
            Commands commands,
            Store<Position> positions,
            Store<Health> healths,
            Store<Enemy> enemies) {
        if (current.points <= 0) {
            commands.destroy(entity);
            var fresh = commands.create();
            position.x(0);
            position.y(0);
            health.points = FULL;
            positions.add(commands, fresh, position);
            healths.add(commands, fresh, health);
            enemies.add(commands, fresh);
        }
    }
}
