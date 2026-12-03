package be.imgn.ecs.tests;

import be.imgn.ecs.EntityId;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Simulation;
import be.imgn.ecs.tests.components.Target;

/// The milestone's host over a field component; it has no `@Inject` constructor, so only the generated
/// contribution's `Provider<TargetCleanup>` reaches it, through inject's default factory.
public final class TargetCleanup {

    @Simulation
    void forget(Target target, @EntityId long self, World world) {
        if (target.entity == self || !world.isAlive(target.entity)) {
            target.entity = 0L;
        }
    }
}
