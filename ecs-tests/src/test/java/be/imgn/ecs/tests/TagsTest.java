package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Engine;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Enemy;
import be.imgn.ecs.tests.components.Frozen;
import be.imgn.ecs.tests.components.Health;
import be.imgn.inject.Injector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// Tags compiled by the processor, an interface tag (`Enemy`) and a class tag (`Frozen`), through the world, its
/// stores and systems' `Commands`.
class TagsTest {

    private final Injector injector = Injectors.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void tagsByTypeAndByInstance() {
        var byType = world.create();
        var byValue = world.create();
        var byOwn = world.create();

        world.add(byType, Enemy.class);
        world.add(byType, Frozen.class);
        world.add(byValue, world.newValue(Enemy.class));
        world.add(byValue, world.newValue(Frozen.class));
        world.add(byOwn, new Enemy() {});
        world.add(byOwn, new Frozen());

        for (var entity : new long[] {byType, byValue, byOwn}) {
            assertThat(world.has(entity, Enemy.class)).isTrue();
            assertThat(world.has(entity, Frozen.class)).isTrue();
        }

        // A present tag is left as it is.
        world.add(byType, new Frozen());
        world.add(byType, Enemy.class);
        assertThat(world.has(byType, Enemy.class)).isTrue();
        assertThat(world.has(byType, Frozen.class)).isTrue();

        world.remove(byType, Enemy.class);
        world.remove(byType, Enemy.class);
        assertThat(world.has(byType, Enemy.class)).isFalse();
        assertThat(world.has(byType, Frozen.class)).isTrue();
    }

    @Test
    void tagStores() {
        var enemies = world.store(Enemy.class);
        var frozen = world.store(Frozen.class);
        var entity = world.create();
        var other = world.create();
        var enemy = world.newValue(Enemy.class);
        var ice = new Frozen();

        enemies.add(entity);
        frozen.add(entity, ice);
        enemies.add(entity, enemy);
        assertThat(enemies.has(entity)).isTrue();
        assertThat(frozen.has(entity)).isTrue();
        assertThat(enemies.has(other)).isFalse();

        // Reading and writing a tag copy nothing once the entity is known to have it.
        enemies.read(entity, enemy);
        enemies.write(entity, enemy);
        frozen.read(entity, ice);
        frozen.write(entity, ice);
        assertThatThrownBy(() -> frozen.read(other, ice))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Entity " + other + " lacks component " + Frozen.class.getName());
        assertThatThrownBy(() -> enemies.write(other, enemy))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Entity " + other + " lacks component " + Enemy.class.getName());

        frozen.remove(entity);
        enemies.remove(other);
        assertThat(frozen.has(entity)).isFalse();
        assertThat(enemies.has(entity)).isTrue();
    }

    // Warden freezes enemies and thaws everyone else, through Commands.
    @Test
    void tagsRecordedThroughCommands() {
        var enemy = healthy(Enemy.class);
        var frozenEnemy = healthy(Enemy.class, Frozen.class);
        var thawing = healthy(Frozen.class);
        var bystander = healthy();
        var warding = engine.systems(Warding.class);

        warding.tick(1);

        assertThat(world.has(enemy, Frozen.class)).isTrue();
        assertThat(world.has(frozenEnemy, Frozen.class)).isTrue();
        assertThat(world.has(thawing, Frozen.class)).isFalse();
        assertThat(world.has(bystander, Frozen.class)).isFalse();
        assertThat(world.has(enemy, Enemy.class)).isTrue();

        world.remove(enemy, Enemy.class);
        warding.tick(1);

        assertThat(world.has(enemy, Frozen.class)).isFalse();
        assertThat(world.has(frozenEnemy, Frozen.class)).isTrue();
    }

    private long healthy(Class<?>... tags) {
        var entity = world.create();
        world.add(entity, Health.class);
        for (var tag : tags) {
            world.add(entity, tag);
        }
        return entity;
    }
}
