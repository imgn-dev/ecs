package be.imgn.ecs.tests;

import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Engine;
import be.imgn.gaia.processing.testing.TestCompiler;
import java.nio.file.Path;
import java.util.List;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/// Components, a user group with its phase, and the hosts using them, compiled in three steps and loaded together;
/// then components recompiled to another layout, or missing, under hosts compiled against the first version.
class SeparateCompilationTest {

    private static final String LAYOUT_MISMATCH = "was compiled against component %s with layout 0x";

    private static final JavaFileObject SPEED = speed("""
            @Component
            public class Speed {
                public float value;
            }
            """);
    private static final JavaFileObject SPEED_WITH_A_FIELD_ADDED = speed("""
            @Component
            public class Speed {
                public float value;
                public float max;
            }
            """);
    private static final JavaFileObject SPEED_AS_ACCESSORS = speed("""
            @Component
            public interface Speed {
                float value();

                void value(float value);
            }
            """);
    private static final JavaFileObject SPOT = spot("x");
    private static final JavaFileObject SPOT_RENAMED = spot("left");
    private static final JavaFileObject SEEN = seen("times");
    private static final JavaFileObject SEEN_RENAMED = seen("count");

    private static final JavaFileObject SIM = TestCompiler.source("fixture.groups.Sim", """
            package fixture.groups;

            import be.imgn.ecs.GroupingAnnotation;
            import java.lang.annotation.ElementType;
            import java.lang.annotation.Target;

            @GroupingAnnotation
            @Target(ElementType.METHOD)
            public @interface Sim {}
            """);
    private static final JavaFileObject PRE_SIM = TestCompiler.source("fixture.groups.PreSim", """
            package fixture.groups;

            import be.imgn.ecs.PhaseAnnotation;
            import java.lang.annotation.ElementType;
            import java.lang.annotation.Target;

            @PhaseAnnotation(group = Sim.class, before = Sim.class)
            @Target(ElementType.METHOD)
            public @interface PreSim {}
            """);

    private static final JavaFileObject MOVER = TestCompiler.source("fixture.hosts.Mover", """
            package fixture.hosts;

            import be.imgn.ecs.Read;
            import be.imgn.inject.Inject;
            import be.imgn.inject.Singleton;
            import fixture.core.Speed;
            import fixture.core.Spot;
            import fixture.groups.PreSim;
            import fixture.groups.Sim;

            @Singleton
            public final class Mover {
                private int warmed;

                @Inject
                public Mover() {
                    Constructions.count++;
                }

                public int warmed() {
                    return warmed;
                }

                @Sim
                void move(Spot spot, @Read Speed speed) {
                    spot.x(spot.x() + speed.value);
                }

                @PreSim
                void warm() {
                    warmed++;
                }
            }
            """);
    private static final JavaFileObject WATCHER = TestCompiler.source("fixture.hosts.Watcher", """
            package fixture.hosts;

            import be.imgn.ecs.OnAdd;
            import be.imgn.ecs.Read;
            import be.imgn.inject.Inject;
            import be.imgn.inject.Singleton;
            import fixture.core.Seen;

            @Singleton
            public final class Watcher {
                private int noticed;

                @Inject
                public Watcher() {
                    Constructions.count++;
                }

                public int noticed() {
                    return noticed;
                }

                @OnAdd
                void notice(@Read Seen seen) {
                    noticed++;
                }
            }
            """);
    private static final JavaFileObject CONSTRUCTIONS = TestCompiler.source("fixture.hosts.Constructions", """
            package fixture.hosts;

            public final class Constructions {
                public static int count;

                private Constructions() {}
            }
            """);
    private static final JavaFileObject SCENARIO = TestCompiler.source("fixture.hosts.Scenario", """
            package fixture.hosts;

            import be.imgn.ecs.Engine;
            import be.imgn.ecs.EngineConfig;
            import be.imgn.ecs.spi.SystemContribution;
            import be.imgn.ecs.spi.SystemInfo;
            import be.imgn.inject.Injector;
            import be.imgn.inject.TypeLiteral;
            import fixture.core.Seen;
            import fixture.core.Speed;
            import fixture.core.Spot;
            import fixture.groups.Sim;
            import java.util.Set;
            import java.util.function.BiFunction;

            public final class Scenario implements BiFunction<Injector, String, String> {
                @Override
                public String apply(Injector injector, String step) {
                    return switch (step) {
                        case "run" -> run(injector);
                        case "filtered" -> filtered();
                        default -> throw new IllegalArgumentException(step);
                    };
                }

                private static String run(Injector injector) {
                    var engine = injector.getInstance(Engine.class);
                    var world = engine.world();
                    var entity = world.create();
                    var spot = world.newValue(Spot.class);
                    spot.x(1);
                    world.add(entity, spot);
                    var speed = new Speed();
                    speed.value = 2;
                    world.add(entity, speed);
                    world.add(entity, new Seen());
                    engine.systems(Sim.class).tick(1);
                    engine.systems(Sim.class).tick(1);
                    world.store(Spot.class).read(entity, spot);
                    var groupType = "";
                    for (var contribution : injector.getInstance(new TypeLiteral<Set<SystemContribution>>() {})) {
                        if (contribution.hostType() == Mover.class) {
                            for (var member : contribution.members()) {
                                if (member instanceof SystemInfo info && info.method().equals("warm")) {
                                    groupType = String.valueOf(info.groupType());
                                }
                            }
                        }
                    }
                    return spot.x() + " " + injector.getInstance(Mover.class).warmed() + " "
                            + injector.getInstance(Watcher.class).noticed() + " " + groupType;
                }

                private static String filtered() {
                    var config = EngineConfig.defaults().groupFilter(group -> group != Sim.class);
                    try (var injector = Injector.builder().bind(EngineConfig.class, config).build()) {
                        var engine = injector.getInstance(Engine.class);
                        return engine.hasSystem(Mover.class, "warm") + " " + engine.hasSystem(Mover.class, "move");
                    }
                }
            }
            """);

    @TempDir
    private Path directory;

    private static JavaFileObject speed(String declaration) {
        return TestCompiler.source("fixture.core.Speed", """
                package fixture.core;

                import be.imgn.ecs.Component;

                %s""".formatted(declaration));
    }

    private static JavaFileObject spot(String name) {
        return TestCompiler.source("fixture.core.Spot", """
                package fixture.core;

                import be.imgn.ecs.Component;

                @Component
                public interface Spot {
                    float %1$s();

                    void %1$s(float %1$s);
                }
                """.formatted(name));
    }

    private static JavaFileObject seen(String name) {
        return TestCompiler.source("fixture.core.Seen", """
                package fixture.core;

                import be.imgn.ecs.Component;

                @Component
                public class Seen {
                    public int %s;
                }
                """.formatted(name));
    }

    private Path compile(String name, List<Path> classPath, JavaFileObject... sources) {
        var compilation = IsolatedFixture.compile(classPath, sources);
        assertThat(compilation).succeeded().hadNoWarnings();
        return IsolatedFixture.write(compilation, directory.resolve(name));
    }

    // The three steps: components, the group and its phase, then the hosts against both.
    private List<Path> steps() {
        var core = compile("core", List.of(), SPEED, SPOT, SEEN);
        var groups = compile("groups", List.of(), SIM, PRE_SIM);
        var hosts = compile("hosts", List.of(core, groups), MOVER, WATCHER, CONSTRUCTIONS, SCENARIO);
        return List.of(hosts, groups, core);
    }

    private static String scenario(List<Path> classes, String step) {
        return IsolatedFixture.isolated(
                classes,
                injector -> IsolatedFixture.scenario("fixture.hosts.Scenario").apply(injector, step));
    }

    // The fixture's count of host constructions, read through the isolated loader the scenario runs with.
    private static int constructions() {
        try {
            var type = Thread.currentThread().getContextClassLoader().loadClass("fixture.hosts.Constructions");
            return type.getField("count").getInt(null);
        } catch (ReflectiveOperationException e) {
            throw new LinkageError(e.getMessage(), e);
        }
    }

    private static void assertFailsEngineBuild(List<Path> classes, String... fragments) {
        IsolatedFixture.isolated(classes, injector -> {
            var thrown = assertThatThrownBy(() -> injector.getInstance(Engine.class))
                    .isInstanceOf(IllegalStateException.class);
            for (var fragment : fragments) {
                thrown.hasMessageContaining(fragment);
            }
            return "";
        });
    }

    @Test
    void threeStepsBuildAndTickWithThePhaseSystemInTheUserGroup() {
        var classes = steps();

        assertThat(scenario(classes, "run")).isEqualTo("5.0 2 1 interface fixture.groups.Sim");
        assertThat(scenario(classes, "filtered")).isEqualTo("false false");
    }

    @Test
    void aFieldAddedFailsEngineBuildNamingTheStaleSystem() {
        var classes = steps();
        var changed = compile("changed", List.of(), SPEED_WITH_A_FIELD_ADDED, SPOT, SEEN);

        assertFailsEngineBuild(
                List.of(classes.get(0), classes.get(1), changed),
                "fixture.hosts.Mover.move (file:",
                LAYOUT_MISMATCH.formatted("fixture.core.Speed"),
                "but fixture.core.Speed on the path has layout 0x",
                ": recompile file:");
    }

    @Test
    void anAccessorRenamedFailsEngineBuild() {
        var classes = steps();
        var changed = compile("changed", List.of(), SPEED, SPOT_RENAMED, SEEN);

        assertFailsEngineBuild(
                List.of(classes.get(0), classes.get(1), changed),
                "fixture.hosts.Mover.move (",
                LAYOUT_MISMATCH.formatted("fixture.core.Spot"));
    }

    @Test
    void aFieldTurnedIntoAnAccessorPairFailsEngineBuild() {
        var classes = steps();
        var changed = compile("changed", List.of(), SPEED_AS_ACCESSORS, SPOT, SEEN);

        assertFailsEngineBuild(
                List.of(classes.get(0), classes.get(1), changed),
                "fixture.hosts.Mover.move (",
                LAYOUT_MISMATCH.formatted("fixture.core.Speed"));
    }

    @Test
    void aStaleObserverFailsEngineBuild() {
        var classes = steps();
        var changed = compile("changed", List.of(), SPEED, SPOT, SEEN_RENAMED);

        assertFailsEngineBuild(
                List.of(classes.get(0), classes.get(1), changed),
                "fixture.hosts.Watcher.notice (",
                LAYOUT_MISMATCH.formatted("fixture.core.Seen"));
    }

    @Test
    void aComponentMissingFromThePathFailsEngineBuildNamingIt() {
        var classes = steps();

        assertFailsEngineBuild(
                List.of(classes.get(0), classes.get(1)),
                "fixture.hosts.Mover.move (",
                "uses component fixture.core.",
                "which has no descriptor on the path");
        IsolatedFixture.isolated(List.of(classes.get(0), classes.get(1)), injector -> {
            assertThatThrownBy(() -> injector.getInstance(Engine.class)).isInstanceOf(IllegalStateException.class);
            assertThat(constructions())
                    .as("hosts constructed before the failure")
                    .isZero();
            return "";
        });
    }
}
