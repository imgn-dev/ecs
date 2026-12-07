package be.imgn.ecs.docs.examples.handlesandactivation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Engine;
import be.imgn.ecs.HostHandle;
import be.imgn.ecs.SystemHandle;
import be.imgn.ecs.World;
import be.imgn.inject.Injector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class HandlesAndActivationExamplesTest {

    private final Injector injector = Injector.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void aStandaloneSystemRunsOnlyWhenItsHandleTicks() {
        obstacle(3, 1);
        obstacle(10, 2);

        SystemHandle<Navigation> rebuild = engine.system(Navigation.class, "rebuildPaths");
        rebuild.tick(0);
        float reach = rebuild.bean().reach();

        assertThat(reach).isEqualTo(12);
        assertThat(rebuild.group()).isEmpty();
    }

    @Test
    void aSystemHandleTogglesOneSystem() {
        var sim = engine.systems(Sim.class);
        SystemHandle<Radar> sweep = engine.system(Radar.class, "sweep");

        sweep.deactivate();
        sim.tick(1);
        sweep.activate();
        sim.tick(1);

        assertThat(sweep.bean().sweeps()).isOne();
        assertThat(sweep.bean().reports()).isEqualTo(2);
    }

    @Test
    void aHostHandleTogglesEverySystemOfTheHostInTheGroup() {
        var sim = engine.systems(Sim.class);
        HostHandle<Radar> radar = sim.host(Radar.class);

        radar.deactivate();
        sim.tick(1);

        assertThat(radar.isActive()).isFalse();
        assertThat(radar.bean().sweeps()).isZero();
        assertThat(radar.bean().reports()).isZero();
    }

    @Test
    void aSystemDeactivatesAnotherThroughItsCommands() {
        var sim = engine.systems(Sim.class);
        for (int tick = 0; tick < 5; tick++) {
            sim.tick(1);
        }

        var radar = sim.host(Radar.class);
        assertThat(radar.isActive()).isFalse();
        assertThat(radar.bean().sweeps()).isEqualTo(3);
        assertThat(engine.hasSystem(Radar.class, "sweep")).isTrue();
        assertThat(engine.hasSystem(Radar.class, "scan")).isFalse();
    }

    @Test
    void aDeactivationAppliedAtAnEarlierFlushPointStopsALaterSystemInTheSameTick() {
        engine.systems(Shift.class).tick(1);

        assertThat(engine.system(Lamp.class, "glow").bean().glows()).isZero();
        assertThat(engine.system(Lamp.class, "glow").isActive()).isFalse();
    }

    @Test
    void anUnknownSystemIsRefused() {
        assertThatThrownBy(() -> engine.system(Radar.class, "scan")).isInstanceOf(IllegalArgumentException.class);
    }

    private void obstacle(float x, float radius) {
        long entity = world.create();
        var position = world.newValue(Position.class);
        position.x(x);
        world.add(entity, position);
        var obstacle = world.newValue(Obstacle.class);
        obstacle.radius(radius);
        world.add(entity, obstacle);
    }
}
