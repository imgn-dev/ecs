package be.imgn.ecs.docs.examples.structuralchanges;

import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Read;

public class Deaths {
    @Combat
    void die(@Read Health health, @EntityId long entity, Commands commands) {
        if (health.points() <= 0) {
            commands.destroy(entity);
        }
    }
}
