package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.assertOneError;
import static be.imgn.ecs.processor.Fixtures.classPathOf;
import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.compileWithoutProcessor;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;

import java.nio.file.Path;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/// Provided values: the declaration checks of value annotations, and the checks of providers, consumers, placement
/// and order.
class ValueErrorsTest {

    private static final String HOST = """
            package example;

            import be.imgn.ecs.Delta;
            import be.imgn.ecs.EntityId;
            import be.imgn.ecs.Read;
            import be.imgn.ecs.Standalone;
            import be.imgn.ecs.With;
            import be.imgn.inject.Inject;
            import org.jspecify.annotations.Nullable;

            public final class Mistakes {
                %s
            }
            """;

    private static final String BOTH = "@Target({ElementType.METHOD, ElementType.PARAMETER})";

    private static final String PROVIDER = """
            package example;

            import be.imgn.inject.ConditionalOnProperty;

            %s
            public final class %s {
                @Update
                @RenderAlpha
                float alpha() {
                    return 0f;
                }
            }
            """;

    private static JavaFileObject host(String members) {
        return source("example.Mistakes", HOST.formatted(members));
    }

    private static void assertHostError(String message, String marker, String members) {
        assertOneError(message, HOST.formatted(members), marker, ValueFixtures.with(host(members)));
    }

    private static void assertValueError(String message, String marker, String type, String annotations) {
        var text = """
                package example;

                import be.imgn.ecs.AspectAnnotation;
                import be.imgn.ecs.GroupingAnnotation;
                import be.imgn.ecs.PhaseAnnotation;
                import be.imgn.ecs.ValueAnnotation;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Retention;
                import java.lang.annotation.RetentionPolicy;
                import java.lang.annotation.Target;

                @ValueAnnotation(%s)
                %s
                public @interface Mistake {}
                """.formatted(type, annotations);
        assertOneError(message, text, marker, ValueFixtures.with(source("example.Mistake", text)));
    }

    @Test
    void voidValue() {
        assertValueError("@Mistake has no value with void", "@ValueAnnotation", "void.class", BOTH);
    }

    @Test
    void genericValue() {
        assertValueError(
                "The value of @Mistake, java.util.List, is generic", "@ValueAnnotation", "java.util.List.class", BOTH);
    }

    @Test
    void innerClassOfAGenericClass() {
        var outer = source("example.Outer", """
                package example;

                public class Outer<T> {
                    public class Inner {}
                }
                """);
        var text = """
                package example;

                import be.imgn.ecs.ValueAnnotation;

                @ValueAnnotation(Outer.Inner.class)
                public @interface Mistake {}
                """;
        assertOneError(
                "The value of @Mistake, example.Outer.Inner, is generic",
                text,
                "@ValueAnnotation",
                ValueFixtures.with(outer, source("example.Mistake", text)));
    }

    @Test
    void arrayOfAGenericClass() {
        assertValueError("is generic", "@ValueAnnotation", "java.util.List[].class", BOTH);
    }

    @Test
    void componentValue() {
        assertValueError(
                "The value of @Mistake, example.Position, is a component", "@ValueAnnotation", "Position.class", BOTH);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Store", "Query", "World", "Commands"})
    void ecsTypeValue(String type) {
        assertValueError("is an ecs type", "@ValueAnnotation", "be.imgn.ecs." + type + ".class", BOTH);
    }

    @Test
    void inaccessibleValue() {
        var text = """
                package example;

                import be.imgn.ecs.ValueAnnotation;

                public class Holder {
                    private static class Secret {}

                    @ValueAnnotation(Secret.class)
                    public @interface Hidden {}
                }
                """;
        assertOneError(
                "The value of @Hidden, example.Holder.Secret, is not accessible from example",
                text,
                "@ValueAnnotation",
                ValueFixtures.with(source("example.Holder", text)));
    }

    @Test
    void sourceRetention() {
        assertValueError(
                "@Mistake has SOURCE retention",
                "@Retention",
                "float.class",
                BOTH + "\n@Retention(RetentionPolicy.SOURCE)");
    }

    @Test
    void targetWithoutParameters() {
        assertValueError("its @Target excludes parameters", "@Target", "float.class", "@Target(ElementType.METHOD)");
    }

    @Test
    void targetWithoutMethods() {
        assertValueError("its @Target excludes methods", "@Target", "float.class", "@Target(ElementType.PARAMETER)");
    }

    @Test
    void targetWithoutMethodsAndParameters() {
        assertValueError(
                "its @Target excludes methods and parameters: add ElementType.METHOD and ElementType.PARAMETER",
                "@Target",
                "float.class",
                "@Target(ElementType.FIELD)");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "GroupingAnnotation:@GroupingAnnotation",
                "PhaseAnnotation:@PhaseAnnotation(group = Update.class, after = Update.class)",
                "AspectAnnotation:@AspectAnnotation(with = Position.class)"
            })
    void markedTwice(String mark) {
        var name = mark.substring(0, mark.indexOf(':'));
        assertValueError(
                "@Mistake is marked both @ValueAnnotation and @" + name,
                "@ValueAnnotation",
                "float.class",
                BOTH + "\n" + mark.substring(mark.indexOf(':') + 1));
    }

    @Test
    void valueWithoutTargetAndArrayValuesAreAccepted() {
        var any = source("example.Anywhere", """
                package example;

                import be.imgn.ecs.ValueAnnotation;

                @ValueAnnotation(int[].class)
                public @interface Anywhere {}
                """);
        var compilation = compile(ValueFixtures.with(any));
        assertThat(compilation).succeeded();
        assertThat(compilation).generatedSourceFile("example.$Anywhere$$Value");
    }

    @Test
    void providerOfAPerEntitySystem() {
        assertHostError(
                "a provides @RenderAlpha, and a provider runs once per tick, with no entity, while a requires"
                        + " components",
                "float a",
                "@Update @RenderAlpha float a(Position position) {\n return 0f;\n }");
    }

    @Test
    void providerWithARequirement() {
        assertHostError(
                "a requires components and runs per entity",
                "float a",
                "@Update @With(Enemy.class) @RenderAlpha float a() {\n return 0f;\n }");
    }

    @Test
    void providerThatIsNotASystem() {
        assertHostError(
                "@RenderAlpha goes on the system that provides its value and on the system parameters that consume"
                        + " it, and a has no group, phase or @Standalone annotation",
                "float a",
                "@RenderAlpha float a() {\n return 0f;\n }");
    }

    @Test
    void providerReturningAnotherPrimitive() {
        assertHostError(
                "a provides @RenderAlpha, whose value is a float, and returns double: return exactly float",
                "double a",
                "@Update @RenderAlpha double a() {\n return 0;\n }");
    }

    @Test
    void providerReturningVoid() {
        assertHostError(
                "a provides @RenderAlpha, whose value is a float, and returns void",
                "void a",
                "@Update @RenderAlpha void a() {}");
    }

    @Test
    void providerReturningASupertype() {
        assertHostError(
                "a provides @ActiveCamera, whose value is a example.Camera, and returns java.lang.Object",
                "Object a",
                "@Update @ActiveCamera Object a() {\n return new Camera();\n }");
    }

    @Test
    void providerReturningASubtype() {
        var sub = source("example.SubCamera", """
                package example;

                public class SubCamera extends Camera {}
                """);
        var members = "@Update @ActiveCamera SubCamera a() {\n return new SubCamera();\n }";
        assertOneError(
                "a provides @ActiveCamera, whose value is a example.Camera, and returns example.SubCamera",
                HOST.formatted(members),
                "SubCamera a",
                ValueFixtures.with(sub, host(members)));
    }

    @Test
    void nullablePrimitiveProvider() {
        assertHostError(
                "a provides @RenderAlpha, whose value is a float, which is never null: remove @Nullable",
                "float a",
                "@Update @RenderAlpha @Nullable float a() {\n return 0f;\n }");
    }

    @Test
    void providerConsumingItsOwnValue() {
        assertHostError(
                "a provides @RenderAlpha and takes it as alpha, and a provider cannot consume the value it provides",
                "float a",
                "@Update @RenderAlpha float a(@RenderAlpha float alpha) {\n return alpha;\n }");
    }

    @Test
    void nonVoidSystemWithoutValueAnnotation() {
        assertHostError(
                "A system method returns void, unless it provides a value: return void, or annotate a with the value"
                        + " annotation of the value it returns",
                "float a",
                "@Update float a() {\n return 0f;\n }");
    }

    @Test
    void twoValueAnnotationsOnAProvider() {
        assertHostError(
                "A system provides one value, and a has 2 value annotations: keep one",
                "Camera a",
                "@Update @RenderAlpha @ActiveCamera Camera a() {\n return new Camera();\n }");
    }

    @Test
    void twoProvidersInOneHost() {
        assertHostError(
                "@RenderAlpha has one provider, and Mistakes provides it with both a and b: keep one",
                "float b",
                "@Update @RenderAlpha float a() {\n return 0f;\n }\n"
                        + "@Standalone @RenderAlpha float b() {\n return 1f;\n }");
    }

    private static JavaFileObject provider(String name, String annotation) {
        return source("example." + name, PROVIDER.formatted(annotation, name));
    }

    @Test
    void twoUnconditionalProvidersInOneCompilation() {
        assertOneError(
                "@RenderAlpha has one provider per engine, and both example.First.alpha and example.Second.alpha"
                        + " provide it unconditionally",
                PROVIDER.formatted("", "Second"),
                "float alpha",
                ValueFixtures.with(provider("First", ""), provider("Second", "")));
    }

    @Test
    void conditionalProvidersCompile() {
        var conditional = "@ConditionalOnProperty(\"desktop\")";
        assertThat(compile(ValueFixtures.with(provider("First", conditional), provider("Second", conditional))))
                .succeeded();
        assertThat(compile(ValueFixtures.with(provider("First", ""), provider("Second", conditional))))
                .succeeded();
    }

    @Test
    void consumerOfAnotherType() {
        assertHostError(
                "alpha consumes @RenderAlpha, whose value is a float, and is a double: declare it float",
                "double alpha",
                "@Update void a(@RenderAlpha double alpha) {}");
    }

    @Test
    void consumerOfASubtype() {
        assertHostError(
                "camera consumes @ActiveCamera, whose value is a example.Camera, and is a java.lang.Object",
                "Object camera",
                "@Update void a(@ActiveCamera Object camera) {}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Delta", "EntityId", "Read"})
    void consumerWithAnotherAnnotation(String annotation) {
        assertHostError(
                "@RenderAlpha and @" + annotation + " both annotate alpha, which takes the value only: remove @"
                        + annotation,
                "float alpha",
                "@Update void a(Position position, @RenderAlpha @" + annotation + " float alpha) {}");
    }

    @Test
    void consumerWithTwoValueAnnotations() {
        assertHostError(
                "A value parameter takes one value, and camera has 2 value annotations: keep one",
                "Camera camera",
                "@Update void a(@RenderAlpha @ActiveCamera Camera camera) {}");
    }

    @Test
    void consumerOfAConstructor() {
        assertHostError(
                "@RenderAlpha goes on the system that provides its value and on the system parameters that consume"
                        + " it, and alpha is a parameter of the constructor of Mistakes",
                "float alpha",
                "@Inject\npublic Mistakes(@RenderAlpha float alpha) {}\n@Update void a() {}");
    }

    @Test
    void consumerOfAMethodThatIsNotASystem() {
        assertHostError(
                "alpha is a parameter of a, which is not a system",
                "float alpha",
                "void a(@RenderAlpha float alpha) {}");
    }

    @Test
    void nullablePrimitiveConsumer() {
        assertHostError(
                "@Nullable applies to a reference value, and @RenderAlpha's is a float, which is never null",
                "float alpha",
                "@Update void a(@RenderAlpha @Nullable float alpha) {}");
    }

    @Test
    void nullableReferenceConsumerCompiles() {
        assertThat(compile(ValueFixtures.with(host("@Update void a(@ActiveCamera @Nullable Camera camera) {}"))))
                .succeeded();
    }

    @Test
    void valueAnnotationOnAField() {
        var text = """
                package example;

                import be.imgn.ecs.ValueAnnotation;

                public final class Holder {
                    @ValueAnnotation(float.class)
                    public @interface Anywhere {}

                    @Anywhere
                    float alpha;
                }
                """;
        assertOneError(
                "@Anywhere goes on the system that provides its value and on the system parameters that consume it,"
                        + " and alpha is a field",
                text,
                "@Anywhere",
                ValueFixtures.with(source("example.Holder", text)));
    }

    @Test
    void valueAnnotationOnAType() {
        var text = """
                package example;

                import be.imgn.ecs.ValueAnnotation;

                @Holder.Anywhere
                public final class Holder {
                    @ValueAnnotation(float.class)
                    public @interface Anywhere {}
                }
                """;
        assertOneError(
                "and Holder is a class", text, "@Holder.Anywhere", ValueFixtures.with(source("example.Holder", text)));
    }

    @Test
    void valueAnnotationOnAnAnnotationTypeAndAnEnum() {
        var text = """
                package example;

                import be.imgn.ecs.ValueAnnotation;

                public final class Holder {
                    @ValueAnnotation(float.class)
                    public @interface Anywhere {}

                    @Anywhere
                    public @interface Marked {}

                    @Anywhere
                    public enum Shade { DARK }
                }
                """;
        var compilation = compile(ValueFixtures.with(source("example.Holder", text)));

        assertThat(compilation).failed();
        assertThat(compilation).hadErrorContaining("and Marked is an annotation type: remove it");
        assertThat(compilation).hadErrorContaining("and Shade is an enum: remove it");
    }

    @Test
    void valueAnnotationOnAConstructor() {
        var text = """
                package example;

                import be.imgn.ecs.ValueAnnotation;

                public final class Holder {
                    @ValueAnnotation(float.class)
                    public @interface Anywhere {}

                    @Anywhere
                    public Holder() {}
                }
                """;
        assertOneError(
                "and the constructor of Holder is not a system: remove it",
                text,
                "@Anywhere",
                ValueFixtures.with(source("example.Holder", text)));
    }

    @Test
    void valueAnnotationFromAClassFileWithoutDescriptor(@TempDir Path directory) {
        var annotation = ValueFixtures.value("Elapsed", "float.class");
        var compiled = compileWithoutProcessor(annotation);
        assertThat(compiled).succeeded();
        var members = "@Update void a(@Elapsed float elapsed) {}";
        var text = HOST.formatted(members);
        var compilation =
                compile(classPathOf(compiled, directory), PhaseFixtures.with(ValueFixtures.CAMERA, host(members)));
        assertThat(compilation)
                .hadErrorContaining("The value annotation @Elapsed has no descriptor, $Elapsed$$Value: compile it with"
                        + " ecs-processor")
                .onLine(Fixtures.lineOf(text, "float elapsed"));
        assertThat(compilation).hadErrorCount(1);
    }

    @Test
    void consumerInAPhaseBeforeItsProvider() {
        var members = "@Update @RenderAlpha float provide() {\n return 0f;\n }\n"
                + "@PreUpdate void consume(@RenderAlpha float alpha) {}";
        assertHostError(
                "The systems of @Update form an ordering cycle: example.Mistakes.provide -(provides @RenderAlpha)->"
                        + " example.Mistakes.consume -> the end of @PreUpdate -> the start of @Update ->"
                        + " example.Mistakes.provide: move the consumer to a phase that runs after its provider's, or"
                        + " the provider to an earlier one",
                "float provide",
                members);
    }

    @Test
    void providersConsumingEachOther() {
        var members = "@Update @RenderAlpha float a(@ActiveCamera @Nullable Camera camera) {\n return 0f;\n }\n"
                + "@Update @ActiveCamera Camera b(@RenderAlpha float alpha) {\n return new Camera();\n }";
        assertHostError(
                "example.Mistakes.a -(provides @RenderAlpha)-> example.Mistakes.b -(provides @ActiveCamera)->"
                        + " example.Mistakes.a",
                "float a",
                members);
    }
}
