package be.imgn.ecs.docs.examples.templates;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Engine;
import be.imgn.ecs.World;
import be.imgn.inject.Injector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class TemplatesExamplesTest {

    private final Injector injector = Injector.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void aWaveSpawnsGoblinsAtTheirOwnPositionsAndAnArcher() {
        engine.systems(Wave.class).tick(1);

        assertThat(world.query(Aspect.with(Enemy.class, Health.class)).count()).isEqualTo(11);
        assertThat(world.query(Aspect.with(Bow.class)).count()).isOne();
        var position = world.newValue(Position.class);
        float sum = 0;
        try (var cursor =
                world.query(Aspect.with(Enemy.class).without(Bow.class)).cursor()) {
            while (cursor.next()) {
                world.store(Position.class).read(cursor.entity(), position);
                sum += position.x();
            }
        }
        assertThat(sum).isEqualTo(90);
    }

    @Test
    void aSpawnBetweenTicksCopiesTheTemplate() {
        var enemies = injector.getInstance(Enemies.class);

        long archer = world.spawn(enemies.archer());

        var health = world.newValue(Health.class);
        world.store(Health.class).read(archer, health);
        assertThat(health.points()).isEqualTo(30);
        assertThat(world.has(archer, Enemy.class)).isTrue();
        assertThat(world.has(archer, Bow.class)).isTrue();
    }
}
