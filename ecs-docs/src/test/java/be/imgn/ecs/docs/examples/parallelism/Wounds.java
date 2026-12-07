package be.imgn.ecs.docs.examples.parallelism;

import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Parallel;

public class Wounds {
    @Sim
    @Parallel
    void bleed(Health health, @EntityId long entity, Commands commands) {
        health.points(health.points() - 1);
        if (health.points() <= 0) {
            commands.destroy(entity);
        }
    }
}
