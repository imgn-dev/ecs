package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.assertOneError;
import static be.imgn.ecs.processor.Fixtures.lineOf;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.ecs.processor.SystemFixtures.with;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;

import org.junit.jupiter.api.Test;

class SystemErrorsTest {

    private static void assertHostError(String message, String marker, String text) {
        assertOneError(message, text, marker, with(source("example.Host", text)));
    }

    // A host with one system method, whose signature and annotations are given.
    private static void assertSystemError(String message, String marker, String method) {
        assertHostError(message, marker, """
                package example;

                import be.imgn.ecs.Delta;
                import be.imgn.ecs.EntityId;
                import be.imgn.ecs.Read;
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
                "A system parameter is a component, World, @Delta float or @EntityId long, and name is a"
                        + " java.lang.String",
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
                "@Read applies to component parameters, not to @Delta",
                "float delta",
                "@Simulation void a(Position position, @Read @Delta float delta) {}");
    }

    @Test
    void entityIdWithRead() {
        assertSystemError(
                "@Read applies to component parameters, not to @EntityId",
                "long self",
                "@Simulation void a(Position position, @Read @EntityId long self) {}");
    }

    @Test
    void readOnANonComponent() {
        assertSystemError(
                "@Read applies to component parameters, and java.lang.String is not a component",
                "String name",
                "@Simulation void a(Position position, @Read String name) {}");
    }

    @Test
    void readOnWorld() {
        assertSystemError(
                "@Read applies to component parameters, and World is not one",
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
