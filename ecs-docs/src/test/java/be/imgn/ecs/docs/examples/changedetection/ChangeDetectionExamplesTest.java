package be.imgn.ecs.docs.examples.changedetection;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Engine;
import be.imgn.ecs.World;
import be.imgn.inject.Injector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ChangeDetectionExamplesTest {

    private final Injector injector = Injector.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void aChangedSystemRunsOnlyForTheEntitiesWhoseHealthChanged() {
        long first = entity(10);
        entity(10);
        entity(10);
        var display = engine.systems(Display.class);
        var bars = engine.system(HealthBars.class, "refresh").bean();
        var wounds = engine.system(Wounds.class, "count").bean();

        display.tick(1);
        assertThat(bars.refreshed()).isEqualTo(3);
        display.tick(1);
        assertThat(bars.refreshed()).isEqualTo(3);

        var health = world.newValue(Health.class);
        health.points(4);
        world.store(Health.class).write(first, health);
        display.tick(1);
        assertThat(bars.refreshed()).isEqualTo(4);
        assertThat(wounds.wounded()).isOne();
        var bar = world.newValue(HealthBar.class);
        world.store(HealthBar.class).read(first, bar);
        assertThat(bar.width()).isEqualTo(2);

        world.store(Health.class).write(first, health);
        display.tick(1);
        assertThat(bars.refreshed()).isEqualTo(4);
        assertThat(wounds.wounded()).isZero();
    }

    @Test
    void anAddedSystemSeesAnEnemyOnce() {
        var display = engine.systems(Display.class);
        long enemy = world.create();
        world.add(enemy, Enemy.class);

        display.tick(1);
        display.tick(1);

        var announcer = engine.system(Announcer.class, "announce").bean();
        assertThat(announcer.latest()).isEqualTo(enemy);
        assertThat(announcer.announced()).isOne();
    }

    private long entity(int points) {
        long entity = world.create();
        var health = world.newValue(Health.class);
        health.points(points);
        world.add(entity, health);
        world.add(entity, world.newValue(HealthBar.class));
        return entity;
    }
}
