package be.imgn.ecs.docs.examples.scheduling;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Engine;
import be.imgn.ecs.Render;
import be.imgn.ecs.Update;
import be.imgn.ecs.World;
import be.imgn.inject.Injector;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class SchedulingExamplesTest {

    private final Injector injector = Injector.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();
    private final Journal journal = injector.getInstance(Journal.class);

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void theDefinedOrderFollowsPhasesConstraintsThenNames() {
        world.add(world.create(), Body.class);

        engine.systems(Simulation.class).tick(1);

        assertThat(journal.entries())
                .containsExactly(
                        "Sensors.scan",
                        "Steering.steer",
                        "Motion.move",
                        "Motion.drag",
                        "Collisions.detect",
                        "Collisions.resolve");
    }

    @Test
    void theUpdateGroupRunsItsPhasesInOrder() {
        world.add(world.create(), Beacon.class);
        var ticks = new int[] {2};

        loop(engine, () -> ticks[0]-- > 0);

        assertThat(journal.entries())
                .containsExactly("input", "simulate", "resolve", "follow", "input", "simulate", "resolve", "follow");
    }

    private static void loop(Engine engine, BooleanSupplier running) {
        var update = engine.systems(Update.class);
        var render = engine.systems(Render.class);
        while (running.getAsBoolean()) {
            update.tick(1 / 60f);
            render.tick(1 / 60f);
        }
    }
}
