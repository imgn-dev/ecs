package be.imgn.ecs.docs.examples.testing;

import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.With;

public class Poison {
    @Battle
    @With(Poisoned.class)
    void hurt(Health health, @EntityId long entity, Commands commands) {
        health.points(health.points() - 1);
        if (health.points() <= 0) {
            commands.destroy(entity);
        }
    }
}
