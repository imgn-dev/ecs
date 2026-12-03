package be.imgn.ecs.tests;

import be.imgn.ecs.Commands;
import be.imgn.ecs.tests.components.Target;

/// Keeps the provisional handle of the entity it creates in its target, then destroys its target on the next tick:
/// a provisional handle stored in a component stays provisional, so it is stale by then.
public final class Scout {

    @Scouting
    void scout(Target target, Commands commands) {
        if (target.entity == 0L) {
            target.entity = commands.create();
        } else {
            commands.destroy(target.entity);
        }
    }
}
