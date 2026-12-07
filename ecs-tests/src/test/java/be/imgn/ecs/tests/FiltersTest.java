package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Engine;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.modules.Counts;
import be.imgn.ecs.tests.modules.Drawing;
import be.imgn.ecs.tests.modules.Painter;
import be.imgn.ecs.tests.modules.PreDrawing;
import be.imgn.ecs.tests.modules.Stepper;
import be.imgn.ecs.tests.modules.Stepping;
import be.imgn.ecs.tests.modules.Tracker;
import be.imgn.ecs.tests.modules.components.Glow;
import be.imgn.inject.Injector;
import java.lang.annotation.Annotation;
import java.util.Set;
import org.junit.jupiter.api.Test;

/// `EngineConfig` filters and required groups through an engine of the whole module: Milestone 13's headless server,
/// which leaves out a group and a host, and its client, which requires its groups.
class FiltersTest {

    private static Injector injector(EngineConfig config) {
        return Injector.builder().bind(EngineConfig.class, config).build();
    }

    @Test
    void aServerLeavesOutAGroupWithItsPhasesAndAHost() {
        var server = Injectors.config()
                .groupFilter(group -> group != Drawing.class)
                .hostFilter(host -> host != Tracker.class);
        try (var injector = injector(server)) {
            var engine = injector.getInstance(Engine.class);
            var world = engine.world();
            var entity = world.create();
            world.add(entity, world.newValue(Position.class));
            world.add(entity, new Glow());

            engine.systems(Stepping.class).tick(1);
            engine.systems(Drawing.class).tick(1);
            engine.system(Painter.class, "overlay").tick(1);
            var counts = injector.getInstance(Counts.class);

            assertThat(engine.hasSystem(Stepper.class, "step")).isTrue();
            assertThat(engine.hasSystem(Tracker.class, "track")).isFalse();
            assertThatThrownBy(() -> engine.system(Tracker.class, "track"))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(engine.hasSystem(Painter.class, "paint")).isFalse();
            assertThat(engine.hasSystem(Painter.class, "prime")).isFalse();
            assertThat(engine.hasSystem(Painter.class, "overlay")).isTrue();
            assertThat(counts.tracker()).isZero();
            assertThat(counts.tracked()).isZero();
            assertThat(counts.painted()).isZero();
            assertThat(counts.primed()).isZero();
            assertThat(counts.painter()).isOne();
            assertThat(counts.overlaid()).isOne();
        }
    }

    @Test
    void aClientRequiringItsGroupsBuildsAndRunsThem() {
        var client =
                Injectors.config().requireGroups(Set.<Class<? extends Annotation>>of(Stepping.class, Drawing.class));
        try (var injector = injector(client)) {
            var engine = injector.getInstance(Engine.class);
            var world = engine.world();
            world.add(world.create(), new Glow());

            engine.systems(Drawing.class).tick(1);
            var counts = injector.getInstance(Counts.class);

            assertThat(counts.primed()).isOne();
            assertThat(counts.painted()).isOne();
        }
    }

    @Test
    void aRequiredGroupAFilterEmptiesFailsEngineBuild() {
        var config = Injectors.config()
                .groupFilter(group -> group != Drawing.class)
                .requireGroups(Set.<Class<? extends Annotation>>of(Stepping.class, Drawing.class));
        try (var injector = injector(config)) {
            assertThatThrownBy(() -> injector.getInstance(Engine.class))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageStartingWith("Required groups have no system built: " + Drawing.class.getName() + ".");
        }
    }

    @Test
    void requiringAPhaseFailsEngineBuildNamingItsGroup() {
        var config = Injectors.config().requireGroups(Set.<Class<? extends Annotation>>of(PreDrawing.class));
        try (var injector = injector(config)) {
            assertThatThrownBy(() -> injector.getInstance(Engine.class))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining(PreDrawing.class.getName())
                    .hasMessageContaining("is a phase of group " + Drawing.class.getName());
        }
    }
}
