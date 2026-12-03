package be.imgn.ecs.benchmarks.build;

import be.imgn.ecs.EntityId;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.build.components.Target;

/// The milestone's `forget`.
final class TargetCleanup {

    @Simulation
    void forget(Target target, @EntityId long self, World world) {
        if (target.entity == self || !world.isAlive(target.entity)) {
            target.entity = 0L;
        }
    }
}
