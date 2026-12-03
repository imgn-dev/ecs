package be.imgn.ecs.benchmarks.storeaccess;

import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.Target;
import be.imgn.inject.Inject;

/// The accessor-shape host: `follow`, which moves an entity a tenth of the way to its target.
final class AccessorHost {
    static final float PULL = 0.1f;

    private final Position other;

    @Inject
    AccessorHost(World world) {
        other = world.newValue(Position.class);
    }

    @StoreAccessAccessor
    void follow(Position position, @Read Target target, @Read Store<Position> positions) {
        positions.read(target.entity(), other);
        position.x(position.x() + (other.x() - position.x()) * PULL);
        position.y(position.y() + (other.y() - position.y()) * PULL);
    }
}
