package be.imgn.ecs.tests;

import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.tests.components.Enemy;
import be.imgn.ecs.tests.components.Health;
import be.imgn.ecs.tests.components.Position;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.List;

/// Greets the entities that have a position but no health yet, after `Gate` in both of its groups: it records their
/// health and the enemy tag through stores, on the handles it sees, and remembers whom it greeted.
@Singleton
public final class Welcome {

    /// The health a greeted entity gets.
    static final int POINTS = 10;

    private final Health health = new Health();
    private final List<Long> greeted = new ArrayList<>();

    @Inject
    public Welcome() {
        health.points = POINTS;
    }

    /// Returns the entities greeted so far, in order.
    List<Long> greeted() {
        return List.copyOf(greeted);
    }

    @Arrival
    void greet(
            @Read Position position,
            @EntityId long entity,
            Commands commands,
            Store<Health> healths,
            Store<Enemy> enemies) {
        welcome(entity, commands, healths, enemies);
    }

    @LateArrival
    void greetLater(
            @Read Position position,
            @EntityId long entity,
            Commands commands,
            Store<Health> healths,
            Store<Enemy> enemies) {
        welcome(entity, commands, healths, enemies);
    }

    private void welcome(long entity, Commands commands, Store<Health> healths, Store<Enemy> enemies) {
        if (!healths.has(entity)) {
            greeted.add(entity);
            healths.add(commands, entity, health);
            enemies.add(commands, entity);
        }
    }
}
