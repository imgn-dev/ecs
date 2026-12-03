package be.imgn.ecs.tests;

import be.imgn.ecs.EntityId;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Position;
import be.imgn.inject.Inject;

/// Keeps the world's store of positions and uses it from a system, which the store refuses: during a tick, systems
/// take stores as parameters.
public final class Meddler {

    private final Store<Position> positions;

    @Inject
    public Meddler(World world) {
        positions = world.store(Position.class);
    }

    @Meddling
    void meddle(@Read Position position, @EntityId long entity) {
        positions.has(entity);
    }
}
