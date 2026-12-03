package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.assertOneError;
import static be.imgn.ecs.processor.Fixtures.lineOf;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.ecs.processor.SystemFixtures.with;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class SystemErrorsTest {

    private static void assertHostError(String message, String marker, String text) {
        assertOneError(message, text, marker, with(source("example.Host", text)));
    }

    // A host with one system method, whose signature and annotations are given.
    private static void assertSystemError(String message, String marker, String method) {
        assertHostError(message, marker, """
                package example;

                import be.imgn.ecs.Commands;
                import be.imgn.ecs.Delta;
                import be.imgn.ecs.EntityId;
                import be.imgn.ecs.Flush;
                import be.imgn.ecs.Read;
                import be.imgn.ecs.Store;
                import be.imgn.ecs.World;
                import org.jspecify.annotations.Nullable;

                public final class Host {
                    %s
                }
                """.formatted(method));
    }

    @Test
    void parameterOfAnotherType() {
        assertSystemError(
                "A system parameter is a component, World, Commands, Store<C>, @Delta float or @EntityId long, and name"
                        + " is a java.lang.String",
                "String name",
                "@Simulation void a(Position position, String name) {}");
    }

    @Test
    void primitiveWithoutAnnotation() {
        assertSystemError(
                "A primitive system parameter is the delta, @Delta float, or the entity handle, @EntityId long",
                "float delta",
                "@Simulation void a(Position position, float delta) {}");
    }

    @Test
    void deltaOnAnotherType() {
        assertSystemError(
                "@Delta applies to a float parameter, and delta is a double",
                "double delta",
                "@Simulation void a(Position position, @Delta double delta) {}");
    }

    @Test
    void entityIdOnAnotherType() {
        assertSystemError(
                "@EntityId applies to a long parameter, and self is a int",
                "int self",
                "@Simulation void a(Position position, @EntityId int self) {}");
    }

    @Test
    void deltaAndEntityIdOnOneParameter() {
        assertSystemError(
                "@Delta and @EntityId both annotate x: keep one",
                "float x",
                "@Simulation void a(Position position, @Delta @EntityId float x) {}");
    }

    @Test
    void deltaTwice() {
        assertSystemError(
                "@Delta appears twice",
                "float second",
                "@Simulation void a(Position position, @Delta float first,\n            @Delta float second) {}");
    }

    @Test
    void entityIdTwice() {
        assertSystemError(
                "@EntityId appears twice",
                "long second",
                "@Simulation void a(Position position, @EntityId long first,\n            @EntityId long second) {}");
    }

    @Test
    void deltaWithRead() {
        assertSystemError(
                "@Read applies to component and Store parameters, not to @Delta",
                "float delta",
                "@Simulation void a(Position position, @Read @Delta float delta) {}");
    }

    @Test
    void entityIdWithRead() {
        assertSystemError(
                "@Read applies to component and Store parameters, not to @EntityId",
                "long self",
                "@Simulation void a(Position position, @Read @EntityId long self) {}");
    }

    @Test
    void readOnANonComponent() {
        assertSystemError(
                "@Read applies to component and Store parameters, and java.lang.String is not a component",
                "String name",
                "@Simulation void a(Position position, @Read String name) {}");
    }

    @Test
    void readOnWorld() {
        assertSystemError(
                "@Read applies to component and Store parameters, and World is neither",
                "World world",
                "@Simulation void a(Position position, @Read World world) {}");
    }

    @Test
    void nullableComponent() {
        assertSystemError(
                "Optional (@Nullable) component parameters are not supported yet",
                "Velocity velocity",
                "@Simulation void a(Position position, @Nullable Velocity velocity) {}");
    }

    @Test
    void componentTwice() {
        assertSystemError(
                "example.Position appears twice",
                "Position second",
                "@Simulation void a(Position first,\n            Position second) {}");
    }

    @Test
    void worldTwice() {
        assertSystemError(
                "World appears twice",
                "World second",
                "@Simulation void a(Position position, World first,\n            World second) {}");
    }

    @Test
    void noComponentParameter() {
        assertSystemError(
                "A system needs at least one component parameter", "void a", "@Simulation void a(World world) {}");
    }

    @Test
    void onlyCommandsAndStores() {
        assertSystemError(
                "A system needs at least one component parameter, which gives it the entities to run on: Commands and"
                        + " stores alone are not supported yet",
                "void a",
                "@Simulation void a(Commands commands, Store<Position> positions) {}");
    }

    @Test
    void tagAsComponentParameter() {
        assertSystemError(
                "Enemy is a tag, which has no value to pass to a system: use Store<Enemy> to test, add or remove it",
                "Enemy enemy",
                "@Simulation void b(Position position,\n            Enemy enemy) {}");
    }

    @Test
    void rawStore() {
        var text = """
                package example;

                import be.imgn.ecs.Store;

                public final class Host {
                    @Simulation
                    void a(Position position,
                            Store positions) {}
                }
                """;
        // javac warns about the raw type too, which -Werror would make a second error.
        assertOneError(
                List.of("-Xlint:all,-processing,-rawtypes", "-Werror"),
                "The raw Store positions names no component: use Store<C>",
                text,
                "Store positions",
                with(source("example.Host", text)));
    }

    @Test
    void storeOfAWildcard() {
        assertSystemError(
                "The store positions has the wildcard ? extends example.Position for its component: name the"
                        + " component, Store<C>",
                "positions",
                "@Simulation void a(Position position,\n            Store<? extends Position> positions) {}");
    }

    @Test
    void storeOfAnUnboundedWildcard() {
        assertSystemError(
                "The store anything has the wildcard ? for its component",
                "anything",
                "@Simulation void a(Position position,\n            Store<?> anything) {}");
    }

    @Test
    void storeOfANonComponent() {
        assertSystemError(
                "A Store holds a component, and java.lang.String is not a component",
                "Store<String>",
                "@Simulation void c(Position p,\n            Store<String> s) {}");
    }

    @Test
    void storeTwice() {
        assertSystemError(
                "Store<example.Position> appears twice among the parameters of a system, @Read or not: one store"
                        + " reaches every entity's Position",
                "second",
                "@Simulation void a(Velocity velocity, Store<Position> first,\n            Store<Position> second) {}");
    }

    @Test
    void readStoreBesideStore() {
        assertSystemError(
                "Store<example.Position> appears twice among the parameters of a system, @Read or not",
                "second",
                "@Simulation void a(Velocity velocity, @Read Store<Position> first,\n"
                        + "            Store<Position> second) {}");
    }

    @Test
    void commandsTwice() {
        assertSystemError(
                "Commands appears twice among the parameters of a system",
                "second",
                "@Simulation void a(Position position, Commands first,\n            Commands second) {}");
    }

    @Test
    void readOnCommands() {
        assertSystemError(
                "@Read applies to component and Store parameters, and Commands is neither: a system's buffer is never"
                        + " read-only",
                "Commands commands",
                "@Simulation void a(Position position,\n            @Read Commands commands) {}");
    }

    @Test
    void flushOnAMethodThatIsNotASystem() {
        assertSystemError(
                "@Flush applies to systems, and helper has no group annotation: add one, or remove @Flush",
                "void helper",
                "@Simulation void a(Position position) {}\n\n    @Flush\n    void helper() {}");
    }

    @Test
    void flushOutsideAHost() {
        var text = """
                package example;

                import be.imgn.ecs.Flush;

                public final class Helper {
                    @Flush
                    void helper() {}
                }
                """;
        assertOneError(
                "@Flush applies to systems, and helper has no group annotation",
                text,
                "void helper",
                with(source("example.Helper", text)));
    }

    @Test
    void staticMethod() {
        assertSystemError(
                "A system method cannot be static", "void a", "@Simulation static void a(Position position) {}");
    }

    @Test
    void privateMethod() {
        assertSystemError(
                "A system method cannot be private", "void a", "@Simulation private void a(Position position) {}");
    }

    @Test
    void abstractMethod() {
        // An abstract method needs an abstract host, which is an error of its own.
        var text = """
                package example;

                public abstract class Host {
                    @Simulation
                    abstract void a(Position position);
                }
                """;
        var compilation = Fixtures.compile(with(source("example.Host", text)));

        assertThat(compilation)
                .hadErrorContaining("A system method cannot be abstract")
                .onLine(lineOf(text, "void a"));
        assertThat(compilation).hadErrorContaining("A host of systems cannot be abstract");
        assertThat(compilation).hadErrorCount(2);
    }

    @Test
    void genericMethod() {
        assertSystemError(
                "A system method cannot be generic", "void a", "@Simulation <T> void a(Position position) {}");
    }

    @Test
    void methodReturningAValue() {
        assertSystemError(
                "A system method must return void", "int a", "@Simulation int a(Position position) {\n return 0;\n }");
    }

    @Test
    void methodDeclaringCheckedExceptions() {
        assertSystemError(
                "A system method cannot declare checked exceptions",
                "void a",
                "@Simulation void a(Position position) throws java.io.IOException {}");
    }

    @Test
    void twoGroupAnnotations() {
        assertSystemError(
                "has 2 group annotations", "void a", "@Simulation\n    @Render\n    void a(Position position) {}");
    }

    @Test
    void interceptedMethod() {
        assertSystemError(
                "The intercepting annotation @example.Timed would intercept the system a",
                "void a",
                "@Simulation\n    @Timed\n    void a(Position position) {}");
    }

    @Test
    void interceptedHost() {
        assertHostError("would intercept its systems", "class Host", """
                package example;

                @Timed
                public class Host {
                    @Simulation
                    void a(Position position) {}
                }
                """);
    }

    @Test
    void abstractHost() {
        assertHostError("A host of systems cannot be abstract", "class Host", """
                package example;

                public abstract class Host {
                    @Simulation
                    void a(Position position) {}
                }
                """);
    }

    @Test
    void genericHost() {
        assertHostError("A host of systems cannot be generic", "class Host", """
                package example;

                public class Host<T> {
                    @Simulation
                    void a(Position position) {}
                }
                """);
    }

    @Test
    void innerHost() {
        assertHostError("A host of systems cannot be an inner class", "class Inner", """
                package example;

                public class Host {
                    public class Inner {
                        @Simulation
                        void a(Position position) {}
                    }
                }
                """);
    }

    @Test
    void privateHost() {
        assertHostError("A host of systems cannot be private", "class Hidden", """
                package example;

                public class Host {
                    private static class Hidden {
                        @Simulation
                        void a(Position position) {}
                    }
                }
                """);
    }
}
