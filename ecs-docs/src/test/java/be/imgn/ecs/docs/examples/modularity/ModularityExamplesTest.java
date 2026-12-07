package be.imgn.ecs.docs.examples.modularity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Engine;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.docs.Compilations;
import be.imgn.inject.Injector;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ModularityExamplesTest {

    @Test
    void aServerLeavesRenderingOutAndNeverCreatesTheRenderer() {
        var server = EngineConfig.defaults()
                .groupFilter(group -> group != Show.class)
                .requireGroups(Set.of(Serve.class));

        try (var injector = Injector.builder().bind(EngineConfig.class, server).build()) {
            var engine = injector.getInstance(Engine.class);

            assertThat(engine.hasSystem(Physics.class, "drift")).isTrue();
            assertThat(engine.hasSystem(Renderer.class, "draw")).isFalse();
            assertThat(injector.getInstance(Hosts.class).created()).containsExactly("Physics");
        }
    }

    @Test
    void aHostFilterLeavesAHostOut() {
        var config = EngineConfig.defaults().hostFilter(host -> host != Renderer.class);

        try (var injector = Injector.builder().bind(EngineConfig.class, config).build()) {
            var engine = injector.getInstance(Engine.class);

            assertThat(engine.hasSystem(Renderer.class, "draw")).isFalse();
            assertThat(engine.hasSystem(Physics.class, "drift")).isTrue();
        }
    }

    @Test
    void aRequiredGroupLeftEmptyFailsEngineBuild() {
        var config = EngineConfig.defaults()
                .groupFilter(group -> group != Show.class)
                .requireGroups(Set.of(Show.class));

        try (var injector = Injector.builder().bind(EngineConfig.class, config).build()) {
            assertThatThrownBy(() -> injector.getInstance(Engine.class))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageStartingWith("Required groups have no system built: " + Show.class.getName());
        }
    }

    @Test
    void severalEnginesHaveWorldsOfTheirOwn() {
        try (var first = Injector.create();
                var second = Injector.create()) {
            var one = first.getInstance(Engine.class);
            var two = second.getInstance(Engine.class);
            one.world().create();

            assertThat(one.world()).isNotSameAs(two.world());
            assertThat(two.world().entityCount()).isZero();
        }
    }

    @Test
    void theDebugOverlayIsBuiltOnlyWhenItsPropertyIsSet() {
        try (var injector = Injector.create()) {
            assertThat(injector.getInstance(Engine.class).hasSystem(DebugOverlay.class, "outline"))
                    .isFalse();
        }
        System.setProperty("game.debug", "true");
        try (var injector = Injector.create()) {
            assertThat(injector.getInstance(Engine.class).hasSystem(DebugOverlay.class, "outline"))
                    .isTrue();
        } finally {
            System.clearProperty("game.debug");
        }
    }

    @Test
    void theModuleCompiles() {
        var outcome = Compilations.module("modularity", "physics", source -> source);

        assertThat(outcome.errors()).isEmpty();
        assertThat(outcome.compiled()).isTrue();
    }
}
