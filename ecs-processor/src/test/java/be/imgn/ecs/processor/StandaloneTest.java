package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.assertOneError;
import static be.imgn.ecs.processor.Fixtures.classPathOf;
import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.generated;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.gaia.processing.testing.Compilation;
import java.nio.file.Path;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/// Standalone systems: discovery, the checks that keep them out of groups and ordering, and their generated classes.
class StandaloneTest {

    private static final String HOST = """
            package example;

            import be.imgn.ecs.After;
            import be.imgn.ecs.Before;
            import be.imgn.ecs.Delta;
            import be.imgn.ecs.Flush;
            import be.imgn.ecs.Interval;
            import be.imgn.ecs.Read;
            import be.imgn.ecs.Standalone;
            import be.imgn.ecs.World;

            public final class Mistakes {
                %s
            }
            """;

    // A class with a standalone system and a grouped one, in @Update.
    private static final JavaFileObject NAVIGATION = source("example.Navigation", """
            package example;

            import be.imgn.ecs.Standalone;

            public final class Navigation {
                @Standalone
                void rebuildPaths(Position position) {}

                @Update
                void steer(Position position) {}
            }
            """);

    // A class whose only @Update-capable systems are standalone, with a system in another group.
    private static final JavaFileObject PATHS = source("example.Paths", """
            package example;

            import be.imgn.ecs.Standalone;

            public final class Paths {
                @Standalone
                void rebuild() {}

                @Render
                void draw() {}
            }
            """);

    private static JavaFileObject host(String members) {
        return source("example.Mistakes", HOST.formatted(members));
    }

    private static void assertHostError(String message, String marker, String members) {
        var text = HOST.formatted(members);
        assertOneError(message, text, marker, PhaseFixtures.with(NAVIGATION, PATHS, host(members)));
    }

    // The same, with the targets either in the compilation or read from the class files of an earlier one.
    private static void assertTargetError(
            boolean classFiles, Path directory, String message, String marker, String members) {
        if (!classFiles) {
            assertHostError(message, marker, members);
            return;
        }
        var library = compile(PhaseFixtures.with(NAVIGATION, PATHS));
        assertThat(library).succeeded();
        var text = HOST.formatted(members);
        assertOneError(classPathOf(library, directory), message, text, marker, host(members));
    }

    private static Compilation compileHost(String members) {
        var compilation = compile(PhaseFixtures.with(NAVIGATION, PATHS, host(members)));
        assertThat(compilation).succeeded().hadNoWarnings();
        return compilation;
    }

    @ParameterizedTest
    @ValueSource(strings = {"@Update", "@PreUpdate"})
    void standaloneWithAGroupOrAPhase(String annotation) {
        var name = annotation.substring(1);
        assertHostError(
                "@Standalone and @" + name + " both annotate a, and a standalone system is in no group: keep one of"
                        + " them",
                annotation,
                "@Standalone\n    " + annotation + "\n    void a() {}");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "@Before(Navigation.class)",
                "@After(Navigation.class)",
                "@Before.List(@Before(Navigation.class))",
                "@After.List(@After(Navigation.class))"
            })
    void standaloneWithAnOrderingConstraint(String annotation) {
        var name = annotation.startsWith("@Before") ? "@Before" : "@After";
        assertHostError(
                name + " orders systems of a group, and a is @Standalone, which runs only when ticked through its"
                        + " handle: remove " + name,
                annotation,
                "@Standalone\n    " + annotation + "\n    void a() {}");
    }

    @Test
    void standaloneWithFlush() {
        assertHostError(
                "@Flush places a flush point in a group's tick, and a is @Standalone, whose commands are applied at the"
                        + " end of its own tick: remove @Flush",
                "@Flush",
                "@Standalone\n    @Flush\n    void a() {}");
    }

    @Test
    void constraintNamingAStandaloneSystemOfTheSameClass() {
        assertHostError(
                "@Before names Mistakes.s, which is @Standalone: a standalone system runs only when ticked through its"
                        + " handle and is never ordered, so remove @Before",
                "@Before",
                "@Update\n    @Before(method = \"s\")\n    void a() {}\n\n    @Standalone\n    void s() {}");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void constraintNamingAStandaloneSystemOfAnotherClass(boolean classFiles, @TempDir Path directory) {
        assertTargetError(
                classFiles,
                directory,
                "@After names Navigation.rebuildPaths, which is @Standalone: a standalone system runs only when ticked"
                        + " through its handle and is never ordered, so remove @After",
                "@After",
                "@Update\n    @After(value = Navigation.class, method = \"rebuildPaths\")\n    void a() {}");
    }

    @Test
    void standaloneAndGroupedSystemsWithOneName() {
        assertHostError(
                "A class has one system per name, and Mistakes already has a system named tick: rename one of them",
                "void tick(@Delta",
                "@Update\n    void tick() {}\n\n    @Standalone\n    void tick(@Delta float delta) {}");
    }

    @Test
    void twoStandaloneOverloads() {
        assertHostError(
                "A class has one system per name, and Mistakes already has a system named tick: rename one of them",
                "void tick(World",
                "@Standalone\n    void tick() {}\n\n    @Standalone\n    void tick(World world) {}");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void hostLevelConstraintOnAClassWhoseSystemsInThePhaseAreStandalone(boolean classFiles, @TempDir Path directory) {
        assertTargetError(
                classFiles,
                directory,
                "Paths has no @Update system for @After(Paths.class) to order a against: name a host with systems in"
                        + " @Update",
                "@After",
                "@Update\n    @After(Paths.class)\n    void a() {}");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void hostLevelConstraintOnAClassWithGroupedAndStandaloneSystems(boolean classFiles, @TempDir Path directory) {
        var members = "@Update\n    @After(Navigation.class)\n    void a() {}";
        Compilation compilation;
        if (classFiles) {
            var library = compile(PhaseFixtures.with(NAVIGATION, PATHS));
            assertThat(library).succeeded();
            compilation = compile(classPathOf(library, directory), host(members));
        } else {
            compilation = compile(PhaseFixtures.with(NAVIGATION, PATHS, host(members)));
        }

        assertThat(compilation).succeeded().hadNoWarnings();
        assertThat(compilation)
                .generatedSourceFile("example.$Mistakes$$Systems")
                .contains(".withConstraints(new OrderingConstraint(false, \"example.Navigation\", \"\"))");
    }

    @Test
    void aHostWithOnlyStandaloneSystemsGetsAContribution() {
        var compilation = compileHost("@Standalone\n    void a(World world) {}");

        assertThat(compilation)
                .generatedSourceFile("example.$Mistakes$$Systems")
                .contains("info0 = new SystemInfo(\"example.Mistakes\", \"a\", 0, null)"
                        + ".withAccess(new SystemAccess(List.of(), List.of(), false, true, false));")
                .contains("systems.add(new $Mistakes$$a$$System(info0, host(), world));");
    }

    @Test
    void standaloneInfoHasANullGroupAndKeepsItsDeclarationIndex() {
        var compilation = compileHost("""
                @Update
                    void first(Position position) {}

                    @Standalone
                    @Interval(0.5f)
                    void second(Position position, @Read Velocity velocity) {}

                    @Update
                    @After(method = "first")
                    void third(Position position) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Mistakes$$Systems")
                .contains("new SystemInfo(\"example.Mistakes\", \"second\", 1, null, \"example.Position\","
                        + " \"example.Velocity\").withInterval(0.5f)")
                .contains("new SystemInfo(\"example.Mistakes\", \"third\", 2, \"example.Update\", false,"
                        + " \"example.Position\").withGroupType(Update.class).withConstraints(");
    }

    @Test
    void standaloneWithAnAspect() {
        var compilation =
                compileHost("@Standalone\n    @be.imgn.ecs.With(Enemy.class)\n    void a(Position position) {}");

        assertThat(compilation)
                .generatedSourceFile("example.$Mistakes$$Systems")
                .contains("new SystemInfo(\"example.Mistakes\", \"a\", 0, null, \"example.Position\")"
                        + ".withAspect(new String[] {\"example.Position\", \"example.Enemy\"}, new String[] {},"
                        + " new String[] {})");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "void a(Position position, @Read Velocity velocity) {}",
                "void a(@Delta float delta, World world) {}",
                "@Interval(0.25f)\n    void a(@Delta float delta, Position position) {}",
                "@Interval(0.25f)\n    void a() {}"
            })
    void standaloneSystemClassesAreThoseOfGroupedOnes(String method) {
        var standalone = compileHost("@Standalone\n    " + method);
        var grouped = compileHost("@Update\n    " + method);

        var name = "example.$Mistakes$$a$$System";
        assertThat(generated(standalone, name))
                .isEqualTo(generated(grouped, name))
                .contains("super(info, host);");
    }

    @Test
    void standaloneSystemsAreNotInOrderingCycles() {
        compileHost("""
                @Update
                    @Before(method = "b")
                    void a() {}

                    @Update
                    void b() {}

                    @Standalone
                    void c() {}
                """);
    }

    @Test
    void aspectAnnotationsAndParameterAnnotationsAreValidOnStandaloneSystems() {
        compileHost(
                "@Standalone\n    @be.imgn.ecs.Without(Dead.class)\n    void a(Position position, @be.imgn.ecs.EntityId"
                        + " long entity, @Delta float delta) {}");
    }
}
