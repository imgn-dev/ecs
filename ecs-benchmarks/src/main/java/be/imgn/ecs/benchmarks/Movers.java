package be.imgn.ecs.benchmarks;

import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.Velocity;
import be.imgn.ecs.benchmarks.components.VelocityFields;

/// Creates the entities of W1's `move` in either shape, with the spike's values: entity `i` starts at (`i`, `-i`)
/// and moves by (1, 0.5) per second, except one in four, which stands still.
public final class Movers {

    private static final int STILL_EVERY = 4;
    private static final float SLOW = 0.5f;

    private final World world;
    private final Position position;
    private final Velocity velocity;
    private final PositionFields positionFields;
    private final VelocityFields velocityFields;

    /// Creates the values the entities are copied from.
    ///
    /// @param world the world the entities are created in
    public Movers(World world) {
        this.world = world;
        position = world.newValue(Position.class);
        velocity = world.newValue(Velocity.class);
        positionFields = world.newValue(PositionFields.class);
        velocityFields = world.newValue(VelocityFields.class);
    }

    /// Creates an entity with `Position` and `Velocity`.
    ///
    /// @param index the entity's index, which gives its values
    /// @return the entity
    public long accessor(int index) {
        var moving = index % STILL_EVERY != 0;
        position.x(index);
        position.y(-index);
        velocity.dx(moving ? 1 : 0);
        velocity.dy(moving ? SLOW : 0);
        var entity = world.create();
        world.add(entity, position);
        world.add(entity, velocity);
        return entity;
    }

    /// Creates an entity with `PositionFields` and `VelocityFields`.
    ///
    /// @param index the entity's index, which gives its values
    /// @return the entity
    public long field(int index) {
        var moving = index % STILL_EVERY != 0;
        positionFields.x = index;
        positionFields.y = -index;
        velocityFields.dx = moving ? 1 : 0;
        velocityFields.dy = moving ? SLOW : 0;
        var entity = world.create();
        world.add(entity, positionFields);
        world.add(entity, velocityFields);
        return entity;
    }
}
