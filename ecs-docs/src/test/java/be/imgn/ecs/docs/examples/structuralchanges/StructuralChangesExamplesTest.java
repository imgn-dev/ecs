package be.imgn.ecs.docs.examples.structuralchanges;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Engine;
import be.imgn.ecs.World;
import be.imgn.inject.Injector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class StructuralChangesExamplesTest {

    private final Injector injector = Injector.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void aDeadShipLeavesAWreckThatTheSameTickSalvages() {
        long ship = ship(0);
        long survivor = ship(5);

        engine.systems(Combat.class).tick(1);

        assertThat(world.isAlive(ship)).isFalse();
        assertThat(world.isAlive(survivor)).isTrue();
        var wrecks = world.query(Aspect.with(Wreck.class, Position.class));
        assertThat(wrecks.count()).isOne();
        assertThat(engine.system(Salvage.class, "collect").bean().found()).isOne();
    }

    @Test
    void worldCommandsApplyWhenTheLastCursorCloses() {
        ship(0);
        ship(0);
        engine.systems(Combat.class).tick(1);

        var wrecks = world.query(Aspect.with(Wreck.class));
        try (var cursor = wrecks.cursor()) {
            while (cursor.next()) {
                world.commands().destroy(cursor.entity());
            }
        }

        assertThat(wrecks.count()).isZero();
    }

    @Test
    void aFailedTickDiscardsWhatItRecorded() {
        var faults = engine.systems(Faults.class);

        assertThatThrownBy(() -> faults.tick(1)).hasMessage("broken");
        assertThat(world.entityCount()).isZero();

        faults.tick(1);
        assertThat(world.entityCount()).isOne();
    }

    private long ship(int points) {
        long ship = world.create();
        var health = world.newValue(Health.class);
        health.points(points);
        world.add(ship, health);
        var position = world.newValue(Position.class);
        position.x(3);
        position.y(4);
        world.add(ship, position);
        return ship;
    }
}
