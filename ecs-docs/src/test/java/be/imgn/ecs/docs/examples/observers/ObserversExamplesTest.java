package be.imgn.ecs.docs.examples.observers;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Engine;
import be.imgn.ecs.World;
import be.imgn.inject.Injector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ObserversExamplesTest {

    private final Injector injector = Injector.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void anEnemyGainingHealthIsScaledBeforeTheCallReturns() {
        long enemy = world.create();
        world.add(enemy, Enemy.class);
        var health = world.newValue(Health.class);
        health.points(5);
        world.add(enemy, health);

        world.store(Health.class).read(enemy, health);
        assertThat(health.points()).isEqualTo(10);
    }

    @Test
    void losingHealthLeavesACorpseThroughTheObserversCommands() {
        long soldier = world.create();
        world.add(soldier, world.newValue(Health.class));

        world.remove(soldier, Health.class);

        assertThat(world.has(soldier, Corpse.class)).isTrue();
    }

    @Test
    void creationsAndDestructionsAreObserved() {
        var battle = engine.systems(Battle.class);
        battle.tick(1);
        battle.tick(1);

        long fallen = world.create();
        world.add(fallen, world.newValue(Health.class));
        world.destroy(fallen);
        long alive = world.create();
        var health = world.newValue(Health.class);
        health.points(3);
        world.add(alive, health);
        world.destroy(alive);

        var census = injector.getInstance(Census.class);
        assertThat(census.births()).isEqualTo(2);
        assertThat(census.deaths()).isOne();
    }
}
