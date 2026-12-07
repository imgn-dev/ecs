package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.assertOneError;
import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;

import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/// The checks on `@Reads`, `@Writes` and `@Parallel`, each a compile error on the element at fault, and the note for
/// access declared on a standalone system.
class ParallelErrorsTest {

    private static final String HOST = """
            package example;

            import be.imgn.ecs.Commands;
            import be.imgn.ecs.Flush;
            import be.imgn.ecs.Interval;
            import be.imgn.ecs.OnAdd;
            import be.imgn.ecs.Parallel;
            import be.imgn.ecs.Read;
            import be.imgn.ecs.Reads;
            import be.imgn.ecs.RelationStore;
            import be.imgn.ecs.Standalone;
            import be.imgn.ecs.Store;
            import be.imgn.ecs.Writes;

            public final class Mistakes {
                %s
            }
            """;

    private static final JavaFileObject TETHER = source("example.Tether", """
            package example;

            import be.imgn.ecs.Component;
            import be.imgn.ecs.EntityRef;
            import be.imgn.ecs.Relation;

            @Component
            @Relation
            public class Tether {
                @EntityRef
                public long target;
            }
            """);

    private static void assertHostError(String message, String marker, String members) {
        var text = HOST.formatted(members);
        assertOneError(message, text, marker, ValueFixtures.with(TETHER, source("example.Mistakes", text)));
    }

    private static void assertCompiles(String members) {
        var compilation = compile(ValueFixtures.with(TETHER, source("example.Mistakes", HOST.formatted(members))));
        assertThat(compilation).succeeded().hadNoWarnings();
    }

    @Test
    void parallelOnANoEntitySystem() {
        assertHostError(
                "@Parallel splits a system's entities into chunks run on the workers, and a runs once per tick, over"
                        + " no entity: remove @Parallel",
                "@Parallel",
                "@Update\n    @Parallel\n    void a(Commands commands) {}");
    }

    @Test
    void parallelOnAProvider() {
        assertHostError(
                "@Parallel splits a system's entities into chunks run on the workers, and a provides a value, once per"
                        + " tick: remove @Parallel",
                "@Parallel",
                "@Update\n    @Parallel\n    @RenderAlpha\n    float a() {\n        return 1;\n    }");
    }

    @Test
    void parallelOnAnObserver() {
        assertHostError(
                "@Parallel applies to systems, and a is an observer, which runs when the changes it observes are"
                        + " applied, in no group: remove @Parallel",
                "@Parallel",
                "@OnAdd\n    @Parallel\n    void a(Position position) {}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"@Parallel", "@Reads(Health.class)", "@Writes(Health.class)"})
    void onAMethodThatIsNotASystem(String annotation) {
        var name = annotation.contains("(") ? annotation.substring(0, annotation.indexOf('(')) : annotation;
        assertHostError(
                name + " applies to systems, and a has no group, phase or @Standalone annotation: add one, or remove "
                        + name,
                annotation,
                annotation + "\n    void a(Position position) {}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"@Reads(Health.class)", "@Writes(Health.class)"})
    void accessOnAnObserver(String annotation) {
        var name = annotation.substring(0, annotation.indexOf('('));
        assertHostError(
                name + " applies to systems, and a is an observer, which runs when the changes it observes are"
                        + " applied, in no group: remove " + name,
                annotation,
                "@OnAdd\n    " + annotation + "\n    void a(Position position) {}");
    }

    @Test
    void parallelWithAWritableStore() {
        assertHostError(
                "The chunks of the @Parallel system a run at once on several threads, and the writable Store<Health>"
                        + " healths would let them write any entity: make it @Read, or remove @Parallel",
                "Store<Health> healths",
                "@Update\n    @Parallel\n    void a(Position position,\n            Store<Health> healths) {}");
    }

    @Test
    void parallelWithAWritableRelationStore() {
        assertHostError(
                "The chunks of the @Parallel system a run at once on several threads, and the writable"
                        + " RelationStore<Tether> tethers would let them write any entity: make it @Read, or remove"
                        + " @Parallel",
                "RelationStore<Tether> tethers",
                "@Update\n    @Parallel\n    void a(Position position,\n            RelationStore<Tether> tethers) {}");
    }

    @Test
    void parallelReadingAStoreOfAComponentItWrites() {
        assertHostError(
                "The chunks of the @Parallel system a run at once on several threads, and positions reads Position,"
                        + " which a writes: a chunk could read rows another chunk writes; remove the store, or remove"
                        + " @Parallel",
                "@Read Store<Position> positions",
                "@Update\n    @Parallel\n    void a(Position position,\n"
                        + "            @Read Store<Position> positions) {}");
    }

    @Test
    void parallelReadingARelationStoreOfAComponentItDeclaresWritten() {
        assertHostError(
                "The chunks of the @Parallel system a run at once on several threads, and tethers reads Tether, which"
                        + " a writes: a chunk could read rows another chunk writes; remove the store, or remove"
                        + " @Parallel",
                "@Read RelationStore<Tether> tethers",
                "@Update\n    @Parallel\n    @Writes(Tether.class)\n    void a(Position position,\n"
                        + "            @Read RelationStore<Tether> tethers) {}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"int.class", "Health[].class", "void.class"})
    void keyThatIsNoClass(String key) {
        var kind = "int.class".equals(key) ? "a primitive" : "void.class".equals(key) ? "void" : "an array";
        var display = "Health[].class".equals(key) ? "example.Health[]" : key.replace(".class", "");
        assertHostError(
                "A key of @Reads is a class, and " + display + " is " + kind + ": name the class of what a shares,"
                        + " such as a component or a service",
                "@Reads",
                "@Update\n    @Reads(" + key + ")\n    void a(Position position) {}");
    }

    @Test
    void keyThatIsNoClassInWrites() {
        assertHostError(
                "A key of @Writes is a class, and long is a primitive: name the class of what a shares, such as a"
                        + " component or a service",
                "@Writes",
                "@Update\n    @Writes(long.class)\n    void a(Position position) {}");
    }

    @Test
    void sameKeyReadAndWritten() {
        assertHostError(
                "@Reads and @Writes both name java.lang.String on a: writing implies reading, so keep it in @Writes"
                        + " only",
                "@Writes",
                "@Update\n    @Reads({Health.class, String.class})\n    @Writes(String.class)\n"
                        + "    void a(Position position) {}");
    }

    @Test
    void accessOnAStandaloneSystemIsANote() {
        var compilation = compile(ValueFixtures.with(
                TETHER,
                source(
                        "example.Mistakes",
                        HOST.formatted("@Standalone\n    @Reads(Health.class)\n    void a(Position position) {}"))));
        assertThat(compilation)
                .succeeded()
                .hadNoWarnings()
                .hadNoteContaining("@Reads on the standalone system a has no effect: a standalone system runs alone,"
                        + " when ticked through its handle, and conflicts with nothing");
    }

    @Test
    void parallelWithFlushWithIntervalAndStandaloneIsAccepted() {
        assertCompiles("""
                @Update
                    @Parallel
                    @Flush
                    void a(Position position, Commands commands) {}

                    @Update
                    @Parallel
                    @Interval(0.5f)
                    void b(Position position) {}

                    @Standalone
                    @Parallel
                    void c(Position position, @Read Store<Health> healths) {}
                """);
    }

    @Test
    void emptyReadsOnANoEntitySystemIsAccepted() {
        assertCompiles("@Update\n    @Reads({})\n    void a() {}");
    }
}
