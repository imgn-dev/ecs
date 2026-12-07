package be.imgn.ecs.docs.examples.observers;

import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.OnRemove;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.With;
import be.imgn.ecs.World;

public class HealthRules {
    @OnAdd
    @With(Enemy.class)
    void scale(Health health) {
        health.points(health.points() * 2);
    }

    @OnRemove
    void lost(@Read Health health, @EntityId long entity, World world, Commands commands, Store<Corpse> corpses) {
        if (world.isAlive(entity)) {
            corpses.add(commands, entity);
        }
    }
}
