package be.imgn.ecs.tests;

import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.gaia.processing.testing.TestCompiler;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.tools.JavaFileObject;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/// Hosts an inject condition removes take their systems, observers and handles with them, and a value's
/// alternative providers sit on hosts with opposite conditions.
///
/// Each fixture is loaded in a class loader of its own, and `game.debug` is set on the fixture's injector, which its
/// conditions read before system properties, so no global state changes.
class ConditionsTest {

    private static final String DEBUG = "game.debug";

    private static final JavaFileObject MARK = TestCompiler.source("fixture.Mark", """
            package fixture;

            import be.imgn.ecs.Component;

            @Component
            public class Mark {
                public int size;
            }
            """);
    private static final JavaFileObject DRAWN = TestCompiler.source("fixture.Drawn", """
            package fixture;

            import be.imgn.ecs.GroupingAnnotation;
            import java.lang.annotation.ElementType;
            import java.lang.annotation.Target;

            @GroupingAnnotation(parallel = false)
            @Target(ElementType.METHOD)
            public @interface Drawn {}
            """);
    private static final JavaFileObject TALLY = TestCompiler.source("fixture.Tally", """
            package fixture;

            import be.imgn.inject.Inject;
            import be.imgn.inject.Singleton;

            @Singleton
            public final class Tally {
                public int bounds;
                public int drawn;
                public int marked;
                public float scale;
                public int level;

                @Inject
                public Tally() {}
            }
            """);
    private static final JavaFileObject DEBUG_OVERLAY = TestCompiler.source("fixture.DebugOverlay", """
            package fixture;

            import be.imgn.ecs.OnAdd;
            import be.imgn.ecs.Read;
            import be.imgn.ecs.Standalone;
            import be.imgn.inject.ConditionalOnProperty;
            import be.imgn.inject.Inject;

            @ConditionalOnProperty(value = "game.debug", havingValue = "true")
            public final class DebugOverlay {
                private final Tally tally;

                @Inject
                public DebugOverlay(Tally tally) {
                    this.tally = tally;
                }

                @Drawn
                void drawBounds(@Read Mark mark) {
                    tally.bounds++;
                }

                @Standalone
                void draw() {
                    tally.drawn++;
                }

                @OnAdd
                void marked(@Read Mark mark) {
                    tally.marked++;
                }
            }
            """);
    private static final JavaFileObject OVERLAY_SCENARIO = TestCompiler.source("fixture.Scenario", """
            package fixture;

            import be.imgn.ecs.Engine;
            import be.imgn.inject.Injector;
            import java.util.function.BiFunction;

            public final class Scenario implements BiFunction<Injector, String, String> {
                @Override
                public String apply(Injector injector, String step) {
                    var engine = injector.getInstance(Engine.class);
                    var world = engine.world();
                    world.add(world.create(), new Mark());
                    engine.systems(Drawn.class).tick(1);
                    // The loop code of Milestone 13: tick the standalone system only when present.
                    var present = engine.hasSystem(DebugOverlay.class, "draw");
                    if (present) {
                        engine.system(DebugOverlay.class, "draw").tick(1);
                    }
                    var tally = injector.getInstance(Tally.class);
                    return present + " " + engine.hasSystem(DebugOverlay.class, "drawBounds") + " " + tally.bounds
                            + " " + tally.drawn + " " + tally.marked;
                }
            }
            """);

    private static final JavaFileObject SCALE = TestCompiler.source("fixture.Scale", """
            package fixture;

            import be.imgn.ecs.ValueAnnotation;
            import java.lang.annotation.ElementType;
            import java.lang.annotation.Target;

            @ValueAnnotation(float.class)
            @Target({ElementType.METHOD, ElementType.PARAMETER})
            public @interface Scale {}
            """);
    private static final JavaFileObject HIGH_SCALE = TestCompiler.source("fixture.HighScale", """
            package fixture;

            import be.imgn.inject.ConditionalOnProperty;
            import be.imgn.inject.Inject;

            @ConditionalOnProperty(value = "game.debug", havingValue = "true")
            public final class HighScale {
                @Inject
                public HighScale() {}

                @Drawn
                @Scale
                float high() {
                    return 2;
                }
            }
            """);
    private static final JavaFileObject LOW_SCALE = TestCompiler.source("fixture.LowScale", """
            package fixture;

            import be.imgn.inject.ConditionalOnProperty;
            import be.imgn.inject.Inject;

            @ConditionalOnProperty(value = "game.debug", havingValue = "false", matchIfMissing = true)
            public final class LowScale {
                @Inject
                public LowScale() {}

                @Drawn
                @Scale
                float low() {
                    return 1;
                }
            }
            """);
    private static final JavaFileObject SCALE_READER = TestCompiler.source("fixture.ScaleReader", """
            package fixture;

            import be.imgn.inject.Inject;

            public final class ScaleReader {
                private final Tally tally;

                @Inject
                public ScaleReader(Tally tally) {
                    this.tally = tally;
                }

                @Drawn
                void read(@Scale float scale) {
                    tally.scale = scale;
                }
            }
            """);
    private static final JavaFileObject SCALE_SCENARIO = TestCompiler.source("fixture.Scenario", """
            package fixture;

            import be.imgn.ecs.Engine;
            import be.imgn.inject.Injector;
            import java.util.function.BiFunction;

            public final class Scenario implements BiFunction<Injector, String, String> {
                @Override
                public String apply(Injector injector, String step) {
                    var engine = injector.getInstance(Engine.class);
                    engine.systems(Drawn.class).tick(1);
                    return engine.hasSystem(HighScale.class, "high") + " " + engine.hasSystem(LowScale.class, "low")
                            + " " + injector.getInstance(Tally.class).scale;
                }
            }
            """);

    private static final JavaFileObject LEVEL = TestCompiler.source("fixture.Level", """
            package fixture;

            import be.imgn.ecs.ValueAnnotation;
            import java.lang.annotation.ElementType;
            import java.lang.annotation.Target;

            @ValueAnnotation(int.class)
            @Target({ElementType.METHOD, ElementType.PARAMETER})
            public @interface Level {}
            """);
    private static final JavaFileObject STEADY_LEVEL = TestCompiler.source("fixture.SteadyLevel", """
            package fixture;

            import be.imgn.inject.Inject;

            public final class SteadyLevel {
                @Inject
                public SteadyLevel() {}

                @Drawn
                @Level
                int steady() {
                    return 1;
                }
            }
            """);
    private static final JavaFileObject BOOSTED_LEVEL = TestCompiler.source("fixture.BoostedLevel", """
            package fixture;

            import be.imgn.inject.ConditionalOnProperty;
            import be.imgn.inject.Inject;

            @ConditionalOnProperty(value = "game.debug", havingValue = "true")
            public final class BoostedLevel {
                @Inject
                public BoostedLevel() {}

                @Drawn
                @Level
                int boosted() {
                    return 9;
                }
            }
            """);
    private static final JavaFileObject LEVEL_READER = TestCompiler.source("fixture.LevelReader", """
            package fixture;

            import be.imgn.inject.Inject;

            public final class LevelReader {
                private final Tally tally;

                @Inject
                public LevelReader(Tally tally) {
                    this.tally = tally;
                }

                @Drawn
                void read(@Level int level) {
                    tally.level = level;
                }
            }
            """);
    private static final JavaFileObject LEVEL_SCENARIO = TestCompiler.source("fixture.Scenario", """
            package fixture;

            import be.imgn.ecs.Engine;
            import be.imgn.inject.Injector;
            import java.util.function.BiFunction;

            public final class Scenario implements BiFunction<Injector, String, String> {
                @Override
                public String apply(Injector injector, String step) {
                    try {
                        var engine = injector.getInstance(Engine.class);
                        engine.systems(Drawn.class).tick(1);
                        return "built " + injector.getInstance(Tally.class).level;
                    } catch (IllegalStateException e) {
                        return e.getMessage();
                    }
                }
            }
            """);

    private static final JavaFileObject REQUIRING = TestCompiler.source("fixture.Requiring", """
            package fixture;

            import be.imgn.ecs.EngineConfig;
            import be.imgn.inject.Provides;
            import java.util.Set;

            public final class Requiring {
                private Requiring() {}

                @Provides
                static EngineConfig config() {
                    return EngineConfig.defaults().requireGroups(Set.of(Drawn.class));
                }
            }
            """);
    private static final JavaFileObject REQUIRED_SCENARIO = TestCompiler.source("fixture.Scenario", """
            package fixture;

            import be.imgn.ecs.Engine;
            import be.imgn.inject.Injector;
            import java.util.function.BiFunction;

            public final class Scenario implements BiFunction<Injector, String, String> {
                @Override
                public String apply(Injector injector, String step) {
                    try {
                        var engine = injector.getInstance(Engine.class);
                        return "built " + engine.hasSystem(DebugOverlay.class, "drawBounds");
                    } catch (IllegalStateException e) {
                        return e.getMessage();
                    }
                }
            }
            """);

    @TempDir
    private Path directory;

    private Path compile(JavaFileObject... sources) {
        var compilation = IsolatedFixture.compile(sources);
        assertThat(compilation).succeeded().hadNoWarnings();
        return IsolatedFixture.write(compilation, directory);
    }

    // Runs the fixture's scenario with game.debug set on its injector to a value, or left unset.
    private static String run(Path classes, @Nullable String debug) {
        var properties = debug == null ? Map.<String, String>of() : Map.of(DEBUG, debug);
        return IsolatedFixture.isolated(
                List.of(classes),
                properties,
                injector -> IsolatedFixture.scenario("fixture.Scenario").apply(injector, "run"));
    }

    @Test
    void aConditionalHostTakesItsSystemsObserversAndHandlesWithIt() {
        var classes = compile(MARK, DRAWN, TALLY, DEBUG_OVERLAY, OVERLAY_SCENARIO);

        assertThat(run(classes, "true")).isEqualTo("true true 1 1 1");
        assertThat(run(classes, null)).isEqualTo("false false 0 0 0");
        assertThat(run(classes, "false")).isEqualTo("false false 0 0 0");
    }

    @Test
    void twoEnginesBuiltAtOnceInOneJvmDifferByTheirInjectorsProperties() throws Exception {
        var classes = compile(MARK, DRAWN, TALLY, DEBUG_OVERLAY, OVERLAY_SCENARIO);
        var start = new CountDownLatch(1);
        try (var threads = Executors.newFixedThreadPool(2)) {
            var debugging = threads.submit(() -> {
                start.await();
                return run(classes, "true");
            });
            var plain = threads.submit(() -> {
                start.await();
                return run(classes, null);
            });
            start.countDown();

            assertThat(debugging.get(30, TimeUnit.SECONDS)).isEqualTo("true true 1 1 1");
            assertThat(plain.get(30, TimeUnit.SECONDS)).isEqualTo("false false 0 0 0");
        }
        assertThat(System.getProperty(DEBUG)).isNull();
    }

    @Test
    void alternativeProvidersOnHostsWithOppositeConditions() {
        var classes = compile(DRAWN, TALLY, SCALE, HIGH_SCALE, LOW_SCALE, SCALE_READER, SCALE_SCENARIO);

        assertThat(run(classes, "true")).isEqualTo("true false 2.0");
        assertThat(run(classes, null)).isEqualTo("false true 1.0");
        assertThat(run(classes, "false")).isEqualTo("false true 1.0");
    }

    @Test
    void aConditionalBesideAnUnconditionalProviderFailsEngineBuildOnlyWhileItsConditionHolds() {
        var classes = compile(DRAWN, TALLY, LEVEL, STEADY_LEVEL, BOOSTED_LEVEL, LEVEL_READER, LEVEL_SCENARIO);

        assertThat(run(classes, null)).isEqualTo("built 1");
        assertThat(run(classes, "true"))
                .startsWith("Value fixture.Level has two providers, ")
                .contains("fixture.BoostedLevel")
                .contains("fixture.SteadyLevel");
    }

    @Test
    void aRequiredGroupAConditionEmptiesFailsEngineBuild() {
        var classes = compile(MARK, DRAWN, TALLY, DEBUG_OVERLAY, REQUIRING, REQUIRED_SCENARIO);

        assertThat(run(classes, "true")).isEqualTo("built true");
        assertThat(run(classes, null))
                .startsWith("Required groups have no system built: fixture.Drawn. ")
                .contains("an inject condition may remove their hosts");
    }
}
