package be.imgn.ecs.tests;

import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.tests.components.Enemy;
import be.imgn.ecs.tests.components.Frozen;
import be.imgn.ecs.tests.components.Health;

/// Freezes the enemies and thaws everyone else, through a tag store of each kind: an interface tag read, a class
/// tag added with an instance and removed.
public final class Warden {

    private final Frozen ice = new Frozen();

    @Warding
    void guard(
            @Read Health health,
            @EntityId long entity,
            Commands commands,
            @Read Store<Enemy> enemies,
            Store<Frozen> frozen) {
        if (enemies.has(entity)) {
            frozen.add(commands, entity, ice);
        } else if (frozen.has(entity)) {
            frozen.read(entity, ice);
            frozen.remove(commands, entity);
        }
    }
}
