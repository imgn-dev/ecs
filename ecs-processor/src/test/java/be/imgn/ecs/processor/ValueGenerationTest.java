package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.classPathOf;
import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.generated;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.gaia.processing.testing.Compilation;
import be.imgn.gaia.processing.testing.TestCompiler;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/// Generated value descriptors, and the value uses, slots, provisions and reads of contributions and systems: each
/// compiles without a warning under `-Xlint:all -Werror`, with no unchecked cast and no boxing.
class ValueGenerationTest {

    private static final List<String> PRIMITIVES =
            List.of("boolean", "byte", "short", "char", "int", "long", "float", "double");

    private static final Map<String, String> ZEROS = Map.of(
            "boolean", "false",
            "byte", "(byte) 1",
            "short", "(short) 1",
            "char", "'a'",
            "int", "1",
            "long", "1L",
            "float", "1f",
            "double", "1d");

    private static final Pattern WRAPPERS =
            Pattern.compile("\\b(Boolean|Byte|Short|Character|Integer|Long|Float|Double|Object)\\b");

    private static Compilation compileHost(String members, JavaFileObject... others) {
        var text = """
                package example;

                import be.imgn.ecs.Delta;
                import be.imgn.ecs.Interval;
                import be.imgn.ecs.Standalone;
                import org.jspecify.annotations.Nullable;

                public final class Values {
                    %s
                }
                """.formatted(members);
        var sources = new ArrayList<>(List.of(others));
        sources.add(source("example.Values", text));
        var compilation = compile(ValueFixtures.with(sources.toArray(JavaFileObject[]::new)));
        assertThat(compilation).succeeded().hadNoWarnings();
        return compilation;
    }

    private static String capitalized(String primitive) {
        return Character.toUpperCase(primitive.charAt(0)) + primitive.substring(1);
    }

    @Test
    void referenceDescriptor() {
        var compilation = compileHost("@Update\n    void cull(@ActiveCamera @Nullable Camera camera) {}");

        assertThat(compilation)
                .generatedSourceFile("example.$ActiveCamera$$Value")
                .contains("@Singleton\n@IntoSet(ValueDescriptor.class)\n")
                .contains("""
                public final class $ActiveCamera$$Value extends ValueDescriptor {
                    private final ObjectValue<Camera> slot = new ObjectValue<Camera>();

                    @Inject
                    public $ActiveCamera$$Value() {
                        super("example.ActiveCamera", ColumnKind.REFERENCE, "example.Camera");
                    }

                    public ObjectValue<Camera> slot() {
                        return slot;
                    }
                }
                """);
    }

    @Test
    void arrayAndNestedDescriptors() {
        var outer = source("example.Outer", """
                package example;

                import be.imgn.ecs.ValueAnnotation;

                public final class Outer {
                    public static final class Inner {}

                    @ValueAnnotation(Inner[][].class)
                    public @interface Grid {}
                }
                """);
        var compilation = compileHost(
                "@Update\n    @Outer.Grid\n    Outer.Inner[][] grid() {\n        return new Outer.Inner[0][];\n    }",
                outer,
                ValueFixtures.value("Scores", "int[].class"));

        assertThat(compilation)
                .generatedSourceFile("example.$Outer$Grid$$Value")
                .contains("super(\"example.Outer$Grid\", ColumnKind.REFERENCE, \"example.Outer$Inner[][]\");")
                .contains("private final ObjectValue<Outer.Inner[][]> slot");
        assertThat(compilation)
                .generatedSourceFile("example.$Scores$$Value")
                .contains("super(\"example.Scores\", ColumnKind.REFERENCE, \"int[]\");")
                .contains("private final ObjectValue<int[]> slot");
    }

    @Test
    void everyPrimitiveKindWithoutBoxing() {
        var annotations = new ArrayList<JavaFileObject>();
        var members = new StringBuilder();
        for (var primitive : PRIMITIVES) {
            var name = capitalized(primitive) + "Value";
            annotations.add(ValueFixtures.value("The" + name, primitive + ".class"));
            members.append("""
                    @Update
                        @The%1$s
                        %2$s provide%1$s() {
                            return %3$s;
                        }

                        @PostUpdate
                        void consume%1$s(@The%1$s %2$s value) {}

                    """.formatted(name, primitive, ZEROS.get(primitive)));
        }
        var compilation = compileHost(members.toString(), annotations.toArray(JavaFileObject[]::new));

        for (var primitive : PRIMITIVES) {
            var name = capitalized(primitive) + "Value";
            var descriptor = generated(compilation, "example.$The" + name + "$$Value");
            assertThat(descriptor)
                    .contains("private final " + name + " slot = new " + name + "();")
                    .contains("ColumnKind." + primitive.toUpperCase(Locale.ROOT) + ", \"" + primitive + "\"");
            var provider = generated(compilation, "example.$Values$$provide" + name + "$$System");
            var consumer = generated(compilation, "example.$Values$$consume" + name + "$$System");
            assertThat(provider).contains("slot.set(host.provide" + name + "());");
            assertThat(consumer).contains("var value0 = v0.get();").contains("host.consume" + name + "(value0);");
            for (var text : List.of(descriptor, provider, consumer)) {
                assertThat(WRAPPERS.matcher(text).find()).as(text).isFalse();
                assertThat(text).doesNotContain("Provider");
            }
        }
        assertThat(WRAPPERS.matcher(generated(compilation, "example.$Values$$Systems"))
                        .find())
                .isFalse();
    }

    @Test
    void contributionListsEveryValueUse() {
        var compilation = compileHost("""
                @PreUpdate
                    @RenderAlpha
                    float renderAlpha() {
                        return 0.5f;
                    }

                    @Standalone
                    @ActiveCamera
                    @Nullable Camera select(@RenderAlpha float alpha) {
                        return null;
                    }

                    @Update
                    void place(Position position, @RenderAlpha float alpha, @ActiveCamera @Nullable Camera camera) {}
                """);

        var uses = List.of(
                use("renderAlpha", "example.RenderAlpha", "FLOAT, \"float\"", "true, false"),
                use("select", "example.ActiveCamera", "REFERENCE, \"example.Camera\"", "true, true"),
                use("select", "example.RenderAlpha", "FLOAT, \"float\"", "false, false"),
                use("place", "example.RenderAlpha", "FLOAT, \"float\"", "false, false"),
                use("place", "example.ActiveCamera", "REFERENCE, \"example.Camera\"", "false, true"));
        assertThat(compilation)
                .generatedSourceFile("example.$Values$$Systems")
                .contains("    @Override\n    public List<ValueUse> values() {\n        return List.of(\n            "
                        + String.join(",\n            ", uses) + ");\n    }\n")
                .contains("descriptor = ($RenderAlpha$$Value) context.value(\"example.RenderAlpha\");")
                .contains("descriptor = ($ActiveCamera$$Value) context.value(\"example.ActiveCamera\");")
                .contains("info1 = new SystemInfo(\"example.Values\", \"select\", 1, null)"
                        + ".withAccess(new SystemAccess(List.of(), List.of(), false, true, false));")
                .contains("systems.add(new $Values$$select$$System(info1, host(), value0(context).slot(),"
                        + " value1(context).slot()));");
    }

    private static String use(String method, String value, String type, String flags) {
        return "new ValueUse(\"example.Values\", \"" + method + "\", \"" + value + "\", ColumnKind." + type + ", "
                + flags + ")";
    }

    @Test
    void consumerReadsAndChecksItsValuesOncePerRun() {
        var compilation = compileHost(
                "@Update\n    void cull(Position position, @ActiveCamera Camera camera, @ActiveCamera @Nullable Camera"
                        + " maybe) {}");

        assertThat(compilation)
                .generatedSourceFile("example.$Values$$cull$$System")
                .contains(
                        """
                        var value0 = v0.get();
                        if (value0 == null) {
                            throw new IllegalStateException("%s");
                        }
                        var value1 = v1.get();
                        for (int t = 0, count = tableCount; t < count; t++) {
                """.formatted("Value example.ActiveCamera has not been provided, or its provider returned null:"
                                + " annotate the parameter @Nullable, or tick the provider first"))
                .contains("host.cull(c0, value0, value1);");
    }

    // The engine names values by binary name, so the null check of a nested value annotation does too.
    @Test
    void theNullCheckNamesANestedValueByItsBinaryName() {
        var outer = source("example.Outer", """
                package example;

                import be.imgn.ecs.ValueAnnotation;

                public final class Outer {
                    public static final class Inner {}

                    @ValueAnnotation(Inner.class)
                    public @interface Grid {}
                }
                """);
        var compilation = compileHost("@Update\n    void look(@Outer.Grid Outer.Inner grid) {}", outer);

        assertThat(compilation)
                .generatedSourceFile("example.$Values$$look$$System")
                .contains("\"Value example.Outer$Grid has not been provided, or its provider returned null:");
    }

    // NullAway checks the generated code of user modules: a @Nullable value keeps @Nullable when the run passes it
    // to its per-table bodies.
    @Test
    void perTableBodiesKeepANullableValueNullable() {
        var compilation = compileHost(
                "@Update\n    void cull(Position position, @ActiveCamera Camera camera, @ActiveCamera @Nullable Camera"
                        + " maybe) {}");

        assertThat(compilation)
                .generatedSourceFile("example.$Values$$cull$$System")
                .contains("private void runPlain(Table table, Camera value0, @Nullable Camera value1) {")
                .contains("private void runStamping(Table table, Camera value0, @Nullable Camera value1, int start) {");
    }

    @Test
    void intervalConsumerReadsAfterTheIntervalCheck() {
        var compilation = compileHost(
                "@Update\n    @Interval(0.5f)\n    void sample(@Delta float delta, @ActiveCamera Camera camera) {}");

        var text = generated(compilation, "example.$Values$$sample$$System");
        assertThat(text.indexOf("var value0 = v0.get();")).isGreaterThan(text.indexOf("accumulator -= 0.5f;"));
        assertThat(text).contains("host.sample(delta, value0);");
    }

    @Test
    void intervalProviderStoresOnlyWhenItRuns() {
        var compilation = compileHost(
                "@Update\n    @Interval(0.5f)\n    @RenderAlpha\n    float alpha() {\n        return 1f;\n    }");

        assertThat(compilation)
                .generatedSourceFile("example.$Values$$alpha$$System")
                .contains("""
                        accumulator -= 0.5f;
                        slot.set(host.alpha());
                """);
    }

    @Test
    void valueAnnotationFromAClassFile(@TempDir Path directory) {
        var annotation = compile(ValueFixtures.value("Elapsed", "float.class"));
        assertThat(annotation).succeeded();
        var host = source("example.Clock", """
                package example;

                public final class Clock {
                    @Update
                    @Elapsed
                    float elapsed() {
                        return 1f;
                    }

                    @PostUpdate
                    void show(@Elapsed float elapsed) {}
                }
                """);
        var compilation = compile(classPathOf(annotation, directory), PhaseFixtures.with(host));
        assertThat(compilation).succeeded().hadNoWarnings();
        assertThat(compilation)
                .generatedSourceFile("example.$Clock$$Systems")
                .contains("descriptor = ($Elapsed$$Value) context.value(\"example.Elapsed\");");
    }

    private static Compilation compileWithLaterShot(boolean generates) {
        var sources = new ArrayList<>(Fixtures.stubs());
        sources.addAll(List.of(
                ValueFixtures.with(ValueFixtures.value("Snapshot", "Shot.class"), source("example.Values", """
                        package example;

                        public final class Values {
                            @Update
                            @Snapshot
                            Shot take() {
                                return new Shot();
                            }

                            @PostUpdate
                            void keep(@Snapshot Shot shot) {}
                        }
                        """))));
        return TestCompiler.javac()
                .withProcessors(new EcsProcessor(), new LaterShotProcessor(generates))
                .withOptions(Fixtures.OPTIONS.toArray(String[]::new))
                .compile(sources);
    }

    // A value annotation whose T is generated in a later round waits for it, and so do the systems that use it.
    @Test
    void aValueWhoseTypeAnotherProcessorGeneratesWaitsForIt() {
        var compilation = compileWithLaterShot(true);

        assertThat(compilation).succeeded().hadNoWarnings();
        assertThat(compilation)
                .generatedSourceFile("example.$Snapshot$$Value")
                .contains("super(\"example.Snapshot\", ColumnKind.REFERENCE, \"example.Shot\");");
        assertThat(compilation)
                .generatedSourceFile("example.$Values$$Systems")
                .contains(use("take", "example.Snapshot", "REFERENCE, \"example.Shot\"", "true, false"))
                .contains(use("keep", "example.Snapshot", "REFERENCE, \"example.Shot\"", "false, false"));
    }

    // gaia holds the value annotation and its systems back until T resolves, and reports them if it never does.
    @Test
    void aValueWhoseTypeNeverResolvesFails() {
        var compilation = compileWithLaterShot(false);

        assertThat(compilation).failed();
        assertThat(compilation).hadErrorContaining("Could not process example.Snapshot");
    }

    /// Generates the class `example.Shot` in the first round, as another processor would generate a value's type, or
    /// nothing.
    @SupportedAnnotationTypes("*")
    static final class LaterShotProcessor extends AbstractProcessor {

        private final boolean generates;
        private boolean generated;

        LaterShotProcessor(boolean generates) {
            this.generates = generates;
        }

        @Override
        public SourceVersion getSupportedSourceVersion() {
            return SourceVersion.latestSupported();
        }

        @Override
        public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
            if (generates && !generated) {
                generated = true;
                try (var writer = processingEnv
                        .getFiler()
                        .createSourceFile("example.Shot")
                        .openWriter()) {
                    writer.write("""
                            package example;

                            public class Shot {}
                            """);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
            return false;
        }
    }
}
