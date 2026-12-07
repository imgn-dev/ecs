package be.imgn.ecs.tests.ordering;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Store;
import be.imgn.ecs.Update;
import be.imgn.ecs.tests.components.Flare;

/// Creates a flare through its buffer in the update phase, before the flush point by key.
public final class Kindling {

    @Update
    void kindle(Commands commands, Store<Flare> flares) {
        flares.add(commands, commands.create());
    }
}
