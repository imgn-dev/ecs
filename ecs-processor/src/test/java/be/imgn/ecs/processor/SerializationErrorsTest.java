package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.assertOneError;
import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SerializationErrorsTest {

    private static final String TEXTURE = """
            package example;

            public class Texture {}
            """;

    private static void assertComponentError(String message, String marker, String text) {
        assertOneError(message, text, marker, source("example.Texture", TEXTURE), source("example.Broken", text));
    }

    private static void assertCompiles(String text) {
        var compilation = compile(source("example.Texture", TEXTURE), source("example.Fine", text));
        assertThat(compilation).succeeded().hadNoWarnings();
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "Texture|example.Texture",
                "int[]|int[]",
                "Integer|java.lang.Integer",
                "List<String>|java.util.List<java.lang.String>",
                "List<?>|java.util.List<?>"
            })
    void aReferenceFieldOfAnotherTypeThanStringOrAnEnum(String type, String shown) {
        assertComponentError(
                "Broken.skin: field of type " + shown
                        + " cannot be serialized; mark it transient or the component @Component(serialized = false)",
                "skin;",
                """
                package example;

                import be.imgn.ecs.Component;
                import java.util.List;

                @Component
                public class Broken {
                    public float x;
                    public %s skin;
                }
                """.formatted(type));
    }

    @Test
    void anAccessorPairOfAnotherTypeThanStringOrAnEnum() {
        assertComponentError(
                "Broken.skin: accessor pair of type example.Texture cannot be serialized; make the component"
                        + " @Component(serialized = false), or keep the value in a transient field of a class"
                        + " component",
                "Texture skin();",
                """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public interface Broken {
                    float x();

                    void x(float x);

                    Texture skin();

                    void skin(Texture skin);
                }
                """);
    }

    @Test
    void aTransientRelationshipTarget() {
        assertComponentError(
                "Broken.to: the target of a relationship is serialized: remove transient", "long to;", """
                package example;

                import be.imgn.ecs.Component;
                import be.imgn.ecs.EntityRef;
                import be.imgn.ecs.Relation;

                @Component
                @Relation
                public class Broken {
                    @EntityRef
                    public transient long to;
                }
                """);
    }

    @Test
    void transientFieldsOfAnyType() {
        assertCompiles("""
                package example;

                import be.imgn.ecs.Component;
                import be.imgn.ecs.EntityRef;
                import java.util.List;

                @Component
                public class Fine {
                    public float x;
                    public transient Texture texture;
                    public transient int[] cells;
                    public transient Integer boxed;
                    public transient List<String> names;
                    public transient List<?> any;
                    @EntityRef
                    public transient long cached;
                }
                """);
    }

    @Test
    void anUnserializedComponentOfAnyFieldType() {
        assertCompiles("""
                package example;

                import be.imgn.ecs.Component;
                import java.util.List;

                @Component(serialized = false)
                public class Fine {
                    public Texture texture;
                    public int[] cells;
                    public Integer boxed;
                    public List<String> names;
                    public List<?> any;
                }
                """);
    }

    @Test
    void anUnserializedComponentOfAnyAccessorType() {
        assertCompiles("""
                package example;

                import be.imgn.ecs.Component;

                @Component(serialized = false)
                public interface Fine {
                    Texture skin();

                    void skin(Texture skin);
                }
                """);
    }

    @Test
    void anUnserializedRelationshipWithATransientTarget() {
        assertCompiles("""
                package example;

                import be.imgn.ecs.Component;
                import be.imgn.ecs.EntityRef;
                import be.imgn.ecs.Relation;

                @Component(serialized = false)
                @Relation
                public class Fine {
                    @EntityRef
                    public transient long to;
                }
                """);
    }

    @Test
    void anUnserializedTag() {
        assertCompiles("""
                package example;

                import be.imgn.ecs.Component;

                @Component(serialized = false)
                public interface Fine {}
                """);
    }
}
