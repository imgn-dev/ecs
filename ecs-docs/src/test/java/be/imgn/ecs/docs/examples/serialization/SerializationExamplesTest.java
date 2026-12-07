package be.imgn.ecs.docs.examples.serialization;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Engine;
import be.imgn.ecs.World;
import be.imgn.inject.Injector;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SerializationExamplesTest {

    @TempDir
    Path directory;

    private final Injector saving = Injector.create();
    private final Injector loading = Injector.create();
    private final Engine saved = saving.getInstance(Engine.class);
    private final Engine loaded = loading.getInstance(Engine.class);

    @AfterEach
    void close() {
        saving.close();
        loading.close();
    }

    @Test
    void aSnapshotLoadedIntoAnEmptyWorldKeepsItsHandles() throws IOException {
        var world = saved.world();
        long ship = ship(world, "frigate", 3, 4);
        long hunter = ship(world, "corvette", 0, 0);
        world.add(hunter, target(world, ship));
        world.add(ship, Selected.class);
        saved.systems(Frame.class).tick(1);
        var path = directory.resolve("save.bin");

        SaveGame.save(world, path);
        SaveGame.load(loaded.world(), path);

        var copy = loaded.world();
        assertThat(copy.isAlive(ship)).isTrue();
        assertThat(copy.isAlive(hunter)).isTrue();
        assertThat(sprite(copy, ship).name).isEqualTo("frigate");
        assertThat(sprite(copy, ship).texture).isNull();
        assertThat(copy.has(ship, Selected.class)).isFalse();
        assertThat(targetOf(copy, hunter)).isEqualTo(ship);
        var position = copy.newValue(Position.class);
        copy.store(Position.class).read(ship, position);
        assertThat(position.x()).isEqualTo(3);

        loaded.systems(Frame.class).tick(1);
        assertThat(sprite(copy, ship).texture).isEqualTo(new Texture("frigate"));
    }

    @Test
    void aSnapshotLoadedIntoAnotherWorldGetsNewHandlesAndRemappedReferences() throws IOException {
        var world = saved.world();
        long ship = ship(world, "frigate", 3, 4);
        long hunter = ship(world, "corvette", 0, 0);
        world.add(hunter, target(world, ship));
        var path = directory.resolve("save.bin");
        SaveGame.save(world, path);

        var copy = loaded.world();
        long resident = copy.create();
        copy.add(resident, Selected.class);
        SaveGame.load(copy, path);

        assertThat(copy.entityCount()).isEqualTo(3);
        try (var cursor = copy.query(Aspect.with(Target.class)).cursor()) {
            assertThat(cursor.next()).isTrue();
            long target = targetOf(copy, cursor.entity());
            assertThat(target).isNotEqualTo(ship);
            assertThat(sprite(copy, target).name).isEqualTo("frigate");
        }
    }

    private static long ship(World world, String name, float x, float y) {
        long ship = world.create();
        var position = world.newValue(Position.class);
        position.x(x);
        position.y(y);
        world.add(ship, position);
        var sprite = world.newValue(Sprite.class);
        sprite.name = name;
        world.add(ship, sprite);
        return ship;
    }

    private static Target target(World world, long entity) {
        var target = world.newValue(Target.class);
        target.entity(entity);
        return target;
    }

    private static Sprite sprite(World world, long entity) {
        var sprite = world.newValue(Sprite.class);
        world.store(Sprite.class).read(entity, sprite);
        return sprite;
    }

    private static long targetOf(World world, long entity) {
        var target = world.newValue(Target.class);
        world.store(Target.class).read(entity, target);
        return target.entity();
    }
}
