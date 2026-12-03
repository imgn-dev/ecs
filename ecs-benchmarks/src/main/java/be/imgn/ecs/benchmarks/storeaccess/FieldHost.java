package be.imgn.ecs.benchmarks.storeaccess;

import static be.imgn.ecs.benchmarks.storeaccess.AccessorHost.PULL;

import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.TargetFields;
import be.imgn.inject.Inject;

/// The field-shape host: `follow`, which moves an entity a tenth of the way to its target.
final class FieldHost {

    private final PositionFields other;

    @Inject
    FieldHost(World world) {
        other = world.newValue(PositionFields.class);
    }

    @StoreAccessField
    void follow(PositionFields position, @Read TargetFields target, @Read Store<PositionFields> positions) {
        positions.read(target.entity, other);
        position.x += (other.x - position.x) * PULL;
        position.y += (other.y - position.y) * PULL;
    }
}
