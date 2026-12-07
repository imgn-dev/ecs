package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.assertOneError;
import static be.imgn.ecs.processor.Fixtures.classPathOf;
import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.compileWithoutProcessor;
import static be.imgn.ecs.processor.Fixtures.lineOf;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.ecs.processor.SystemFixtures.with;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;

import java.nio.file.Path;
import java.util.List;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RelationErrorsTest {

    private static void assertComponentError(String message, String marker, String text) {
        assertOneError(message, text, marker, source("example.Broken", text));
    }

    // A host with one method, whose signature and annotations are given, beside the relationship fixtures.
    private static void assertHostError(String message, String marker, String method) {
        var text = """
                package example;

                import be.imgn.ecs.OnAdd;
                import be.imgn.ecs.Read;
                import be.imgn.ecs.RelationStore;
                import be.imgn.ecs.Store;

                public final class Host {
                    %s
                }
                """.formatted(method);
        assertOneError(message, text, marker, hostSources(source("example.Host", text)));
    }

    private static JavaFileObject[] hostSources(JavaFileObject host) {
        return with(RelationFixtures.TARGETS, host);
    }

    @Test
    void entityRefOnAFieldThatIsNotLong() {
        assertComponentError(
                "@EntityRef marks a long member, which holds an entity handle, and the field to is a int",
                "@EntityRef",
                """
                package example;

                import be.imgn.ecs.Component;
                import be.imgn.ecs.EntityRef;

                @Component
                public class Broken {
                    @EntityRef
                    public int to;
                }
                """);
    }

    @Test
    void entityRefOnAStaticField() {
        assertComponentError(
                "@EntityRef marks a stored member of a component, and the static field shared is not one",
                "@EntityRef",
                """
                package example;

                import be.imgn.ecs.Component;
                import be.imgn.ecs.EntityRef;

                @Component
                public class Broken {
                    @EntityRef
                    public static long shared;
                    public long to;
                }
                """);
    }

    @Test
    void entityRefOnAFieldOfATypeNoComponentExtends() {
        assertComponentError(
                "@EntityRef marks a stored member of a component, and to is a field of Broken, which is neither a"
                        + " component nor a type a component extends",
                "@EntityRef",
                """
                package example;

                import be.imgn.ecs.EntityRef;

                public final class Broken {
                    @EntityRef
                    public long to;
                }
                """);
    }

    @Test
    void entityRefOnAFieldOfAHost() {
        var text = """
                package example;

                import be.imgn.ecs.EntityRef;
                import be.imgn.ecs.OnAdd;
                import be.imgn.ecs.Read;

                public class Host {
                    @EntityRef
                    long prey;

                    @OnAdd
                    void added(@Read Targets targets) {}
                }
                """;
        assertOneError(
                "@EntityRef marks a stored member of a component, and prey is a field of Host, which declares systems"
                        + " or observers: keep the handle in a component",
                text,
                "@EntityRef",
                hostSources(source("example.Host", text)));
    }

    @Test
    void entityRefOnAGetterThatIsNotLong() {
        assertComponentError(
                "@EntityRef marks a long member, which holds an entity handle, and the getter to() returns int",
                "@EntityRef",
                """
                package example;

                import be.imgn.ecs.Component;
                import be.imgn.ecs.EntityRef;

                @Component
                public interface Broken {
                    @EntityRef
                    int to();

                    void to(int to);
                }
                """);
    }

    @Test
    void entityRefOnASetter() {
        assertComponentError(
                "@EntityRef goes on the getter of an accessor pair, and to(long) is its setter: move it to to()",
                "@EntityRef",
                """
                package example;

                import be.imgn.ecs.Component;
                import be.imgn.ecs.EntityRef;

                @Component
                public interface Broken {
                    long to();

                    @EntityRef
                    void to(long to);
                }
                """);
    }

    @Test
    void entityRefOnAMethodThatIsNotAnAccessor() {
        assertComponentError(
                "@EntityRef marks a stored member of a component, and to() is not an accessor: only an abstract getter"
                        + " is",
                "@EntityRef",
                """
                package example;

                import be.imgn.ecs.Component;
                import be.imgn.ecs.EntityRef;

                @Component
                public class Broken {
                    public long target;

                    @EntityRef
                    public long to() {
                        return target;
                    }
                }
                """);
    }

    @Test
    void entityRefInheritedFromAClassFile(@TempDir Path classes) {
        var base = compileWithoutProcessor(source("lib.Base", """
                package lib;

                import be.imgn.ecs.EntityRef;

                public class Base {
                    @EntityRef
                    public int to;
                }
                """));
        assertThat(base).succeeded();
        var text = """
                package example;

                import be.imgn.ecs.Component;
                import lib.Base;

                @Component
                public class Broken extends Base {}
                """;

        var compilation = compile(classPathOf(base, classes), source("example.Broken", text));

        assertThat(compilation)
                .hadErrorContaining(
                        "@EntityRef marks a long member, which holds an entity handle, and the field to is" + " a int")
                .onLine(lineOf(text, "class Broken"));
        assertThat(compilation).hadErrorCount(1);
    }

    @Test
    void relationOnAClassThatIsNotAComponent() {
        assertComponentError(
                "@Relation marks a component, and Broken is not one: add @Component, or remove @Relation",
                "@Relation",
                """
                package example;

                import be.imgn.ecs.EntityRef;
                import be.imgn.ecs.Relation;

                @Relation
                public class Broken {
                    @EntityRef
                    public long to;
                }
                """);
    }

    @Test
    void relationOnAnInterface() {
        assertComponentError(
                "A relationship's target is a long field, which the runtime writes, so a relationship is a class, and"
                        + " Broken is an interface",
                "interface Broken",
                """
                package example;

                import be.imgn.ecs.Component;
                import be.imgn.ecs.EntityRef;
                import be.imgn.ecs.Relation;

                @Component
                @Relation
                public interface Broken {
                    @EntityRef
                    long to();

                    void to(long to);
                }
                """);
    }

    @Test
    void relationWithoutTarget() {
        assertComponentError(
                "The relationship Broken has no @EntityRef member: mark its target, a long field, with @EntityRef",
                "class Broken",
                """
                package example;

                import be.imgn.ecs.Component;
                import be.imgn.ecs.Relation;

                @Component
                @Relation
                public class Broken {
                    public long to;
                }
                """);
    }

    @Test
    void relationThatIsATag() {
        assertComponentError("The relationship Broken has no @EntityRef member", "class Broken", """
                package example;

                import be.imgn.ecs.Component;
                import be.imgn.ecs.Relation;

                @Component
                @Relation
                public class Broken {}
                """);
    }

    @Test
    void relationWithSeveralTargets() {
        assertComponentError(
                "The relationship Broken has 2 @EntityRef members, from, to, and a relationship has one target",
                "class Broken",
                """
                package example;

                import be.imgn.ecs.Component;
                import be.imgn.ecs.EntityRef;
                import be.imgn.ecs.Relation;

                @Component
                @Relation
                public class Broken {
                    @EntityRef
                    public long from;
                    @EntityRef
                    public long to;
                }
                """);
    }

    @Test
    void relationWhoseTargetIsAnAccessor() {
        assertComponentError(
                "The target of the relationship Broken, to, is an accessor pair, and a target is a long field, which"
                        + " the runtime writes alone: make to a field",
                "long to()",
                """
                package example;

                import be.imgn.ecs.Component;
                import be.imgn.ecs.EntityRef;
                import be.imgn.ecs.Relation;

                @Component
                @Relation
                public abstract class Broken {
                    @EntityRef
                    public abstract long to();

                    public abstract void to(long to);
                }
                """);
    }

    @Test
    void relationWhoseTargetIsFinal() {
        assertComponentError("A component cannot have a final instance field", "public final long to", """
                package example;

                import be.imgn.ecs.Component;
                import be.imgn.ecs.EntityRef;
                import be.imgn.ecs.Relation;

                @Component
                @Relation
                public class Broken {
                    @EntityRef
                    public final long to = 0L;
                }
                """);
    }

    @Test
    void rawRelationStore() {
        var text = """
                package example;

                import be.imgn.ecs.RelationStore;

                public final class Host {
                    @Simulation
                    void a(Position position,
                            RelationStore targets) {}
                }
                """;
        // javac warns about the raw type too, which -Werror would make a second error.
        assertOneError(
                List.of("-Xlint:all,-processing,-rawtypes", "-Werror"),
                "The raw RelationStore targets names no component: use RelationStore<C>",
                text,
                "RelationStore targets",
                hostSources(source("example.Host", text)));
    }

    @Test
    void relationStoreOfAWildcard() {
        assertHostError(
                "The store targets has the wildcard ? extends example.Targets for its component: name the component,"
                        + " RelationStore<C>",
                "RelationStore<? extends Targets> targets",
                "@Simulation void a(Position position,\n            RelationStore<? extends Targets> targets) {}");
    }

    @Test
    void relationStoreOfAClassThatIsNotAComponent() {
        assertHostError(
                "A RelationStore holds a component, and java.lang.String is not a component",
                "RelationStore<String> names",
                "@Simulation void a(Position position,\n            RelationStore<String> names) {}");
    }

    @Test
    void relationStoreOfAComponentThatIsNotARelationship() {
        assertHostError(
                "A RelationStore holds a relationship, a @Relation component, and example.Velocity is not one: use"
                        + " Store<Velocity>",
                "RelationStore<Velocity> velocities",
                "@Simulation void a(Position position,\n            RelationStore<Velocity> velocities) {}");
    }

    @Test
    void relationStoreOfAComponentFromAClassFileThatIsNotARelationship(@TempDir Path classes) {
        var library = compile(SystemFixtures.POSITION, SystemFixtures.VELOCITY, SystemFixtures.SIMULATION);
        assertThat(library).succeeded();
        var text = """
                package app;

                import be.imgn.ecs.RelationStore;
                import example.Position;
                import example.Simulation;
                import example.Velocity;

                public final class Host {
                    @Simulation
                    void a(Position position,
                            RelationStore<Velocity> velocities) {}
                }
                """;

        var compilation = compile(classPathOf(library, classes), source("app.Host", text));

        assertThat(compilation)
                .hadErrorContaining("A RelationStore holds a relationship, a @Relation component, and example.Velocity"
                        + " is not one")
                .onLine(lineOf(text, "RelationStore<Velocity> velocities"));
        assertThat(compilation).hadErrorCount(1);
    }

    @Test
    void storeAndRelationStoreOfOneComponentInASystem() {
        assertHostError(
                "Store<example.Targets> and RelationStore<example.Targets> both appear among the parameters of a"
                        + " system: keep the RelationStore, which is a Store too",
                "RelationStore<Targets> links",
                "@Simulation void a(Position position, Store<Targets> targets,\n"
                        + "            RelationStore<Targets> links) {}");
    }

    @Test
    void storeAndRelationStoreOfOneComponentInAnObserver() {
        assertHostError(
                "Store<example.Targets> and RelationStore<example.Targets> both appear among the parameters of a"
                        + " system",
                "Store<Targets> targets",
                "@OnAdd void a(@Read Targets added, RelationStore<Targets> links,\n"
                        + "            Store<Targets> targets) {}");
    }
}
