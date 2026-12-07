package be.imgn.ecs.tests.templates;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Store;
import be.imgn.ecs.Template;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Enemy;
import be.imgn.ecs.tests.components.Health;
import be.imgn.ecs.tests.components.Position;
import be.imgn.inject.Inject;

/// The milestone's `Enemies`: a goblin recipe whose template is built in the constructor, before engine build.
public final class Enemies {

    private final Template goblin;
    private final Position position;

    /// Creates the recipes.
    ///
    /// @param world the world
    @Inject
    public Enemies(World world) {
        var health = new Health();
        health.points = 30;
        goblin = world.template()
                .with(world.newValue(Position.class))
                .with(health)
                .tag(Enemy.class)
                .build();
        position = world.newValue(Position.class);
    }

    /// Spawns a goblin at (x, y).
    ///
    /// @param commands the buffer
    /// @param positions a store of positions
    /// @param x the x coordinate
    /// @param y the y coordinate
    /// @return the goblin's provisional handle
    public long goblin(Commands commands, Store<Position> positions, float x, float y) {
        long entity = commands.spawn(goblin);
        position.x(x);
        position.y(y);
        positions.add(commands, entity, position);
        return entity;
    }
}
