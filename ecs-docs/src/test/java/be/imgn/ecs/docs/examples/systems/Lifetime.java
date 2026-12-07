package be.imgn.ecs.docs.examples.systems;

import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;

public class Lifetime {
    @Physics
    void age(Age age, @EntityId long entity, Commands commands) {
        age.ticks(age.ticks() + 1);
        if (age.ticks() == 3) {
            commands.destroy(entity);
        }
    }
}
