package be.imgn.ecs.tests;

import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Simulation;
import be.imgn.ecs.tests.components.Target;
import be.imgn.inject.Inject;

/// The milestone's chase: an entity closes a tenth of the distance to its target, whose position it reads through a
/// store.
public final class Chase {

    /// The share of the distance closed per tick.
    static final float PACE = 0.1f;

    private final Position goal;

    @Inject
    public Chase(World world) {
        goal = world.newValue(Position.class);
    }

    @Simulation
    void chase(Position position, @Read Target target, @Read Store<Position> positions) {
        if (positions.has(target.entity)) {
            positions.read(target.entity, goal);
            position.x(position.x() + (goal.x() - position.x()) * PACE);
            position.y(position.y() + (goal.y() - position.y()) * PACE);
        }
    }
}
