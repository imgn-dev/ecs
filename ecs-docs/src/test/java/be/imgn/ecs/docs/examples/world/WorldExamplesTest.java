package be.imgn.ecs.docs.examples.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Engine;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.inject.Injector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class WorldExamplesTest {

    private final Injector injector = Injector.create();

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void theEngineHoldsTheWorld() {
        var engine = injector.getInstance(Engine.class);
        var world = engine.world();

        assertThat(injector.getInstance(World.class)).isSameAs(world);
    }

    @Test
    void aDestroyedHandleIsNeverAliveAgain() {
        var world = injector.getInstance(World.class);

        long ship = world.create();
        world.destroy(ship);
        long next = world.create();

        assertThat(world.isAlive(ship)).isFalse();
        assertThat(world.isAlive(next)).isTrue();
        assertThat(next).isNotEqualTo(ship);
    }

    @Test
    void componentsAreAddedAndRemoved() {
        var world = injector.getInstance(World.class);
        long ship = world.create();

        var position = world.newValue(Position.class);
        position.x(10);
        world.add(ship, position);
        world.add(ship, Docked.class);
        world.remove(ship, Docked.class);

        assertThat(world.has(ship, Position.class)).isTrue();
        assertThat(world.has(ship, Docked.class)).isFalse();
    }

    @Test
    void aStoreReadsAndWritesValues() {
        var world = injector.getInstance(World.class);
        long ship = world.create();
        var position = world.newValue(Position.class);
        position.x(10);
        world.add(ship, position);

        Store<Position> positions = world.store(Position.class);
        positions.read(ship, position);
        position.x(position.x() + 1);
        positions.write(ship, position);

        var read = world.newValue(Position.class);
        positions.read(ship, read);
        assertThat(read.x()).isEqualTo(11);
    }

    @Test
    void theStructureIsFrozenDuringATick() {
        var engine = injector.getInstance(Engine.class);

        assertThatThrownBy(() -> engine.systems(Traffic.class).tick(1)).isInstanceOf(IllegalStateException.class);
        assertThat(engine.world().entityCount()).isZero();
    }
}
