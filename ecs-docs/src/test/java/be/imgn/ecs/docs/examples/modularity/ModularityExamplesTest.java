package be.imgn.ecs.docs.examples.modularity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Engine;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.docs.Compilations;
import be.imgn.inject.Injector;
import java.lang.module.ModuleFinder;
import java.nio.file.Path;
import java.util.ArrayList;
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
        try (var injector = Injector.builder().property("game.debug", "true").build()) {
            assertThat(injector.getInstance(Engine.class).hasSystem(DebugOverlay.class, "outline"))
                    .isTrue();
        }
    }

    @Test
    void aServerAndAClientDifferByACondition() {
        try (var server = Injector.create();
                var client = Injector.builder().property("game.debug", "true").build()) {
            var headless = server.getInstance(Engine.class);
            var windowed = client.getInstance(Engine.class);

            assertThat(headless.hasSystem(DebugOverlay.class, "outline")).isFalse();
            assertThat(windowed.hasSystem(DebugOverlay.class, "outline")).isTrue();
        }
    }

    @Test
    void theModuleCompiles() {
        var outcome = Compilations.module("modularity", "physics", source -> source);

        assertThat(outcome.errors()).isEmpty();
        assertThat(outcome.compiled()).isTrue();
    }

    @Test
    void theModuleFailsToCompileWithoutRequiresTransitive() {
        var outcome = Compilations.module(
                "modularity", "physics", source -> source.replace("requires transitive", "requires"));

        assertThat(outcome.compiled()).isFalse();
        assertThat(outcome.errors()).isNotEmpty();
    }

    @Test
    void injectFindsTheModulesSystemsThroughItsProvidesDirective() throws Exception {
        var finderPath = new ArrayList<Path>();
        finderPath.add(Compilations.withFactories("modularity", "physics"));
        finderPath.addAll(Compilations.modulePath());
        var boot = ModuleLayer.boot();
        var configuration = boot.configuration()
                .resolveAndBind(
                        ModuleFinder.of(finderPath.toArray(Path[]::new)), ModuleFinder.of(), Set.of("game.physics"));
        var layer = boot.defineModulesWithOneLoader(configuration, ClassLoader.getPlatformClassLoader());
        var loader = layer.findLoader("game.physics");
        var thread = Thread.currentThread();
        var previous = thread.getContextClassLoader();
        thread.setContextClassLoader(loader);
        try {
            var injectorType = loader.loadClass("be.imgn.inject.Injector");
            var engineType = loader.loadClass("be.imgn.ecs.Engine");
            var injector = injectorType.getMethod("create").invoke(null);
            try {
                var engine = injectorType.getMethod("getInstance", Class.class).invoke(injector, engineType);
                var built = engineType
                        .getMethod("hasSystem", Class.class, String.class)
                        .invoke(engine, loader.loadClass("game.physics.Physics"), "damp");

                assertThat(built).isEqualTo(true);
            } finally {
                AutoCloseable.class.getMethod("close").invoke(injector);
            }
        } finally {
            thread.setContextClassLoader(previous);
        }
    }
}
