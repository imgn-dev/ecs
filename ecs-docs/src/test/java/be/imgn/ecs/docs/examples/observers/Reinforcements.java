package be.imgn.ecs.docs.examples.observers;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.inject.Inject;

public class Reinforcements {
    private final Health fresh;

    @Inject
    public Reinforcements(World world) {
        fresh = world.newValue(Health.class);
        fresh.points(10);
    }

    @Battle
    void arrive(Commands commands, Store<Health> healths) {
        long soldier = commands.create();
        healths.add(commands, soldier, fresh);
    }
}
