package be.imgn.ecs.docs.examples.systems;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Engine;
import be.imgn.ecs.World;
import be.imgn.inject.Injector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SystemsExamplesTest {

    private final Injector injector = Injector.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();
    private long ship;

    @BeforeEach
    void launch() {
        ship = world.create();
        var velocity = world.newValue(Velocity.class);
        velocity.dx(300);
        velocity.dy(10);
        world.add(ship, velocity);
        world.add(ship, Position.class);
    }

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void theGroupRunsItsMainPhaseThenTheLaterPhase() {
        engine.systems(Physics.class).tick(0.5f);

        assertThat(position()).containsExactly(100f, 5f);
    }

    @Test
    void theStandaloneSystemRunsWhenItsHandleIsTicked() {
        tick(engine);

        assertThat(position()).containsExactly(0f, 0f);
    }

    @Test
    void aSystemRecordsTheDestructionOfItsEntity() {
        var spark = world.create();
        world.add(spark, Age.class);

        for (int i = 0; i < 3; i++) {
            engine.systems(Physics.class).tick(0.5f);
        }

        assertThat(world.isAlive(spark)).isFalse();
        assertThat(world.isAlive(ship)).isTrue();
    }

    @Test
    void aNoEntitySystemRunsOncePerTickAndAnIntervalSystemOncePerInterval() {
        for (int i = 0; i < 4; i++) {
            engine.systems(Physics.class).tick(0.5f);
        }

        var clock = engine.system(Clock.class, "count").bean();
        assertThat(clock.frames()).isEqualTo(4);
        assertThat(clock.saved()).isEqualTo(2f);
    }

    private static void tick(Engine engine) {
        // move, then clamp
        engine.systems(Physics.class).tick(0.5f);
        // runs only when ticked
        engine.system(Teleports.class, "home").tick(0);
    }

    private float[] position() {
        var position = world.newValue(Position.class);
        world.store(Position.class).read(ship, position);
        return new float[] {position.x(), position.y()};
    }
}
