package be.imgn.ecs.benchmarks.entityid;

import be.imgn.ecs.EntityId;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.components.TargetFields;

/// The field-shape host: the milestone's `forget`.
final class FieldHost {

    @EntityIdField
    void forget(TargetFields target, @EntityId long self, World world) {
        if (target.entity == self || !world.isAlive(target.entity)) {
            target.entity = 0L;
        }
    }
}
