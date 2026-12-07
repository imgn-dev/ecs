package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.assertOneError;
import static be.imgn.ecs.processor.Fixtures.classPathOf;
import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.lineOf;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;

import java.nio.file.Path;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/// The kind rule, intervals, names, placements, ordering constraints and ordering cycles: each error on its element.
class OrderingErrorsTest {

    private static final String HOST = """
            package example;

            import be.imgn.ecs.After;
            import be.imgn.ecs.Before;
            import be.imgn.ecs.Delta;
            import be.imgn.ecs.Interval;
            import be.imgn.ecs.Read;
            import be.imgn.ecs.Without;
            import be.imgn.ecs.World;

            public final class Mistakes {
                %s
            }
            """;

    private static final JavaFileObject MOVEMENT = source("example.Movement", """
            package example;

            import be.imgn.ecs.Read;

            public final class Movement {
                @Update
                void move(Position position, @Read Velocity velocity) {}

                @PreUpdate
                void prepare() {}
            }
            """);

    private static final JavaFileObject PAINTER = source("example.Painter", """
            package example;

            public final class Painter {
                @Render
                void paint() {}
            }
            """);

    private static final JavaFileObject ALIVE = source("example.Alive", """
            package example;

            import be.imgn.ecs.AspectAnnotation;
            import java.lang.annotation.ElementType;
            import java.lang.annotation.Target;

            @AspectAnnotation(without = Dead.class)
            @Target(ElementType.METHOD)
            public @interface Alive {}
            """);

    // A host with the given members, compiled with the fixtures; the error is expected on the first line containing
    // the marker.
    private static void assertHostError(String message, String marker, String members) {
        var text = HOST.formatted(members);
        assertOneError(
                message, text, marker, PhaseFixtures.with(MOVEMENT, PAINTER, ALIVE, source("example.Mistakes", text)));
    }

    // The same, with the targets either in the compilation or read from the class files of an earlier one.
    private static void assertTargetError(
            boolean classFiles, Path directory, String message, String marker, String members) {
        if (!classFiles) {
            assertHostError(message, marker, members);
            return;
        }
        var library = compile(PhaseFixtures.with(MOVEMENT, PAINTER));
        assertThat(library).succeeded();
        var text = HOST.formatted(members);
        assertOneError(classPathOf(library, directory), message, text, marker, source("example.Mistakes", text));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0f", "-1f", "Float.NaN", "Float.POSITIVE_INFINITY"})
    void intervalNotPositiveAndFinite(String amount) {
        assertHostError(
                "An interval is a positive, finite amount of delta, and @Interval(",
                "@Interval",
                "@Update\n    @Interval(" + amount + ")\n    void d() {}");
    }

    @Test
    void intervalMessageNamesTheAmount() {
        assertHostError(
                "An interval is a positive, finite amount of delta, and @Interval(-1.0) on d is not: give it an amount"
                        + " above 0",
                "@Interval",
                "@Update\n    @Interval(-1f)\n    void d() {}");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "@Interval(1f)",
                "@Before(Movement.class)",
                "@After(Movement.class)",
                "@Before.List(@Before(Movement.class))",
                "@After.List(@After(Movement.class))"
            })
    void systemAnnotationOnAMethodThatIsNotASystem(String annotation) {
        var name = annotation.startsWith("@Interval")
                ? "@Interval"
                : annotation.startsWith("@Before") ? "@Before" : "@After";
        assertHostError(
                name + " applies to systems, and helper has no group, phase or @Standalone annotation: add one, or"
                        + " remove " + name,
                annotation,
                annotation + "\n    void helper() {}");
    }

    @Test
    void onlyExclusions() {
        assertHostError(
                "The aspect of e requires nothing and only excludes, so e would be a no-entity system",
                "void e",
                "@Update\n    @Without(Dead.class)\n    void e(World world) {}");
    }

    @Test
    void reusableAspectWithOnlyExclusions() {
        assertHostError(
                "The aspect of e requires nothing and only excludes, so e would be a no-entity system",
                "void e",
                "@Update\n    @Alive\n    void e() {}");
    }

    @Test
    void overloadedSystems() {
        assertHostError(
                "A class has one system per name, and Mistakes already has a system named tick: rename one of them",
                "void tick(@Delta",
                "@Update\n    void tick() {}\n\n    @Update\n    void tick(@Delta float delta) {}");
    }

    @Test
    void sameNameInAnotherPhase() {
        assertHostError(
                "A class has one system per name, and Mistakes already has a system named tick",
                "void tick(World",
                "@Update\n    void tick() {}\n\n    @PostUpdate\n    void tick(World world) {}");
    }

    @Test
    void groupAndItsPhase() {
        assertHostError(
                "A system has one group or phase, and a has 2 group or phase annotations: keep one",
                "void a",
                "@Update\n    @PreUpdate\n    void a() {}");
    }

    @Test
    void neitherClassNorMethod() {
        assertHostError(
                "@Before names neither a class nor a method: name a host with its class, one of its systems with"
                        + " method = \"...\", or both",
                "@Before",
                "@Update\n    @Before\n    void a() {}");
    }

    @Test
    void hostLevelOnTheDeclaringClass() {
        assertHostError(
                "@Before(Mistakes.class) names the class of a: name one of its systems with method = \"...\"",
                "@Before",
                "@Update\n    @Before(Mistakes.class)\n    void a() {}\n\n    @Update\n    void b() {}");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void hostLevelWithSystemsInAnotherPhase(boolean classFiles, @TempDir Path directory) {
        assertTargetError(
                classFiles,
                directory,
                "Movement has no @PostUpdate system for @After(Movement.class) to order b against: name one of its"
                        + " systems with method = \"...\"",
                "@After",
                "@PostUpdate\n    @After(Movement.class)\n    void b() {}");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void hostLevelWithoutSystemInTheGroup(boolean classFiles, @TempDir Path directory) {
        assertTargetError(
                classFiles,
                directory,
                "Painter has no @Update system for @After(Painter.class) to order b against: name a host with systems"
                        + " in @Update",
                "@After",
                "@Update\n    @After(Painter.class)\n    void b() {}");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void methodNamingNoSystem(boolean classFiles, @TempDir Path directory) {
        assertTargetError(
                classFiles,
                directory,
                "@Before names Movement.fly, and Movement has no system named fly: name one of its systems",
                "@Before",
                "@Update\n    @Before(value = Movement.class, method = \"fly\")\n    void b() {}");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void methodNamingASystemOfAnotherGroup(boolean classFiles, @TempDir Path directory) {
        assertTargetError(
                classFiles,
                directory,
                "@Before names Painter.paint, which runs in @Render, and b runs in @Update: systems of different groups"
                        + " are never ordered",
                "@Before",
                "@Update\n    @Before(value = Painter.class, method = \"paint\")\n    void b() {}");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void validTargets(boolean classFiles, @TempDir Path directory) {
        var members = "@Update\n    @After(Movement.class)\n    @After(value = Movement.class, method = \"prepare\")\n"
                + "    void b() {}";
        var text = HOST.formatted(members);
        if (classFiles) {
            var library = compile(PhaseFixtures.with(MOVEMENT, PAINTER));
            assertThat(library).succeeded();
            assertThat(compile(classPathOf(library, directory), source("example.Mistakes", text)))
                    .succeeded()
                    .hadNoWarnings();
        } else {
            assertThat(compile(PhaseFixtures.with(MOVEMENT, PAINTER, source("example.Mistakes", text))))
                    .succeeded()
                    .hadNoWarnings();
        }
    }

    @Test
    void systemNamingItself() {
        assertHostError(
                "The system c names itself in @Before: name another system",
                "@Before",
                "@Update\n    @Before(method = \"c\")\n    void c() {}");
    }

    @Test
    void cycleOfTwoSystems() {
        assertHostError(
                "The systems of @Update form an ordering cycle: example.Mistakes.a -> example.Mistakes.b ->"
                        + " example.Mistakes.a: remove or change one of the @Before or @After that close it",
                "void a",
                "@Update\n    @Before(method = \"b\")\n    void a() {}\n\n    @Update\n    @Before(method = \"a\")\n"
                        + "    void b() {}");
    }

    @Test
    void cycleThroughAHostLevelConstraint() {
        var loop = """
                package example;

                import be.imgn.ecs.Before;

                public final class Loop {
                    @Update
                    @Before(value = Mistakes.class, method = "a")
                    void z() {}
                }
                """;
        var text = HOST.formatted("@Update\n    @Before(Loop.class)\n    void a() {}");
        var compilation = compile(PhaseFixtures.with(source("example.Loop", loop), source("example.Mistakes", text)));
        assertThat(compilation)
                .hadErrorContaining("The systems of @Update form an ordering cycle: example.Loop.z ->"
                        + " example.Mistakes.a -> example.Loop.z")
                .onLine(lineOf(loop, "void z"));
        assertThat(compilation).hadErrorCount(1);
    }

    @Test
    void constraintContradictingThePhaseOrder() {
        assertHostError(
                "The systems of @Update form an ordering cycle: example.Mistakes.late -> example.Mistakes.early -> the"
                        + " end of @PreUpdate -> @Update -> the start of @PostUpdate -> example.Mistakes.late",
                "void late",
                "@PostUpdate\n    @Before(method = \"early\")\n    void late() {}\n\n"
                        + "    @PreUpdate\n    void early() {}");
    }

    @Test
    void entityIdOnANoEntitySystemWithAPhase() {
        assertHostError(
                "a is a no-entity system, which runs once per tick with no entity, so @EntityId entity has no entity to"
                        + " take",
                "long entity",
                "@PreUpdate\n    void a(World world,\n            @be.imgn.ecs.EntityId long entity) {}");
    }

    @Test
    void severalErrorsAreAllReported() {
        var text = HOST.formatted("@Update\n    @Before\n    @Interval(0f)\n    void a() {}");
        var compilation = compile(PhaseFixtures.with(source("example.Mistakes", text)));
        assertThat(compilation).hadErrorCount(2);
        assertThat(compilation).hadErrorContaining("@Before names neither").onLine(lineOf(text, "@Before"));
        assertThat(compilation).hadErrorContaining("An interval is").onLine(lineOf(text, "@Interval"));
    }
}
