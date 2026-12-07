package be.imgn.ecs.docs.examples.components;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Engine;
import be.imgn.ecs.World;
import be.imgn.inject.Injector;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ComponentsExamplesTest {

    private final Injector injector = Injector.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void aFieldComponentIsWrittenBackAfterTheCall() {
        var ship = world.create();
        var health = world.newValue(Health.class);
        health.current = 40;
        world.add(ship, health);

        engine.systems(Regen.class).tick(1);

        world.store(Health.class).read(ship, health);
        assertThat(health.current).isEqualTo(45);
    }

    @Test
    void newValuesHoldTheDefaults() {
        var health = world.newValue(Health.class);
        var ship = world.newValue(Ship.class);
        var position = world.newValue(Position.class);

        assertThat(health.current).isEqualTo(100);
        assertThat(health.max).isEqualTo(100);
        assertThat(ship.name).isEqualTo("unnamed");
        assertThat(ship.hull()).isZero();
        assertThat(position.x()).isZero();
    }

    @Test
    void aTagIsPresentOrNot() {
        var ship = world.create();
        world.add(ship, Frozen.class);

        assertThat(world.has(ship, Frozen.class)).isTrue();

        world.remove(ship, Frozen.class);

        assertThat(world.has(ship, Frozen.class)).isFalse();
    }

    @Test
    void aTransientFieldIsStoredButNotSerialized() throws IOException {
        var ship = world.create();
        var cargo = world.newValue(Cargo.class);
        cargo.mass = 12;
        cargo.manifest = List.of("ore");
        world.add(ship, cargo);

        var read = world.newValue(Cargo.class);
        world.store(Cargo.class).read(ship, read);
        assertThat(read.mass).isEqualTo(12);
        assertThat(read.manifest).containsExactly("ore");

        var bytes = new ByteArrayOutputStream();
        world.writeSnapshot(new DataOutputStream(bytes));
        try (var other = Injector.create()) {
            var loaded = other.getInstance(Engine.class).world();
            loaded.readSnapshot(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
            var copy = loaded.newValue(Cargo.class);
            loaded.store(Cargo.class).read(ship, copy);

            assertThat(copy.mass).isEqualTo(12);
            assertThat(copy.manifest).isEmpty();
        }
    }
}
