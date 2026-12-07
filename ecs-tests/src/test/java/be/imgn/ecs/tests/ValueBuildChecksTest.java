package be.imgn.ecs.tests;

import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Engine;
import be.imgn.ecs.tests.ordering.Recorder;
import be.imgn.gaia.processing.testing.TestCompiler;
import java.lang.annotation.Annotation;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/// The engine-build checks of provided values, on modules compiled separately and then recompiled or absent: two
/// providers, a missing provider, nullness, a value recompiled with another type, a cycle through a provider edge,
/// and a value whose annotation's module is absent. Each fails before any factory runs, naming the value.
class ValueBuildChecksTest {

    private static final JavaFileObject ARENA = TestCompiler.source("fixture.Arena", """
            package fixture;

            import be.imgn.ecs.GroupingAnnotation;
            import java.lang.annotation.ElementType;
            import java.lang.annotation.Target;

            @GroupingAnnotation
            @Target(ElementType.METHOD)
            public @interface Arena {}
            """);
    private static final JavaFileObject ARENA_LATE = TestCompiler.source("fixture.ArenaLate", """
            package fixture;

            import be.imgn.ecs.PhaseAnnotation;
            import java.lang.annotation.ElementType;
            import java.lang.annotation.Target;

            @PhaseAnnotation(group = Arena.class, after = Arena.class)
            @Target(ElementType.METHOD)
            public @interface ArenaLate {}
            """);

    @TempDir
    private Path directory;

    @Test
    void providersOfOneValueInTwoModulesFail() {
        var base = base(value("Level", "int"));
        var first = compile("first", List.of(base), host("fixture.a.A", "@Arena @Level int level() { return 1; }"));
        var second = compile("second", List.of(base), host("fixture.b.B", "@Arena @Level int level() { return 2; }"));

        assertFailsEngineBuild(
                List.of(base, first, second),
                "Value fixture.Level has two providers, fixture.a.A#level and fixture.b.B#level: an engine holds"
                        + " exactly one provider per value");
    }

    @Test
    void aConsumerWhoseProvidersModuleIsAbsentFails() {
        var base = base(value("Level", "int"));
        var provider =
                compile("provider", List.of(base), host("fixture.p.P", "@Arena @Level int level() { return 4; }"));
        var consumer = compile("consumer", List.of(base), host("fixture.c.C", """
                @Arena
                void use(@Level int level) {
                    recorder.add("C.use " + level);
                }
                """));

        assertThat(tick(List.of(base, provider, consumer)))
                .containsExactlyInAnyOrder("P.new", "C.new", "C.use 4")
                .endsWith("C.use 4");
        assertFailsEngineBuild(
                List.of(base, consumer),
                "Value fixture.Level is consumed by fixture.c.C#use but has no provider: its provider's module is"
                        + " absent, or its host is excluded");
    }

    @Test
    void aNullableProviderWithANonNullableConsumerFails() {
        var base = base(value("Banner", "String"));
        var provider = compile("provider", List.of(base), host("fixture.p.P", """
                @Arena @Banner @Nullable String banner() { return null; }
                """));
        var consumer = compile("consumer", List.of(base), host("fixture.c.C", "@Arena void show(@Banner String b) {}"));

        assertFailsEngineBuild(
                List.of(base, provider, consumer),
                "Value fixture.Banner's provider fixture.p.P#banner returns @Nullable, but its consumer"
                        + " fixture.c.C#show is not @Nullable: annotate the parameter @Nullable");
    }

    @Test
    void aValueRecompiledWithAnotherReferenceTypeFailsItsStaleConsumer() {
        var original = base(value("Banner", "String"));
        var consumer =
                compile("consumer", List.of(original), host("fixture.c.C", "@Arena void show(@Banner String b) {}"));
        var recompiled = compile("recompiled", List.of(), ARENA, ARENA_LATE, value("Banner", "Integer"));
        var provider = compile("provider", List.of(recompiled), host("fixture.p.P", """
                @Arena @Banner Integer banner() { return 1; }
                """));

        assertFailsEngineBuild(
                List.of(recompiled, provider, consumer),
                "System fixture.c.C#show was compiled against value fixture.Banner of type java.lang.String, but its"
                        + " descriptor has type java.lang.Integer: recompile the system's module");
    }

    @Test
    void aValueRecompiledWithAnotherPrimitiveKindFailsItsStaleConsumer() {
        var original = base(value("Level", "float"));
        var consumer =
                compile("consumer", List.of(original), host("fixture.c.C", "@Arena void use(@Level float l) {}"));
        var recompiled = compile("recompiled", List.of(), ARENA, ARENA_LATE, value("Level", "int"));
        var provider = compile("provider", List.of(recompiled), host("fixture.p.P", """
                @Arena @Level int level() { return 1; }
                """));

        assertFailsEngineBuild(
                List.of(recompiled, provider, consumer),
                "System fixture.c.C#use was compiled against value fixture.Level of type float, but its descriptor has"
                        + " type int: recompile the system's module");
    }

    @Test
    void aValueRecompiledWithAnotherTypeFailsItsStaleProvider() {
        var original = base(value("Banner", "String"));
        var provider = compile("provider", List.of(original), host("fixture.p.P", """
                @Arena @Banner String banner() { return ""; }
                """));
        var recompiled = compile("recompiled", List.of(), ARENA, ARENA_LATE, value("Banner", "Integer"));
        var consumer =
                compile("consumer", List.of(recompiled), host("fixture.c.C", "@Arena void show(@Banner Integer b) {}"));

        assertFailsEngineBuild(
                List.of(recompiled, provider, consumer),
                "System fixture.p.P#banner was compiled against value fixture.Banner of type java.lang.String, but its"
                        + " descriptor has type java.lang.Integer: recompile the system's module");
    }

    // Within one compilation the processor reports this cycle; across modules, engine build does.
    @Test
    void aConsumerInAnEarlierPhaseThanItsProviderAcrossModulesIsACycle() {
        var base = base(value("Level", "int"));
        var provider = compile("provider", List.of(base), host("fixture.p.P", """
                @ArenaLate @Level int level() { return 1; }
                """));
        var consumer = compile("consumer", List.of(base), host("fixture.c.C", "@Arena void use(@Level int level) {}"));

        assertFailsEngineBuild(
                List.of(base, provider, consumer),
                "Ordering cycle in group fixture.Arena: fixture.c.C#use -> exit of fixture.Arena -> entry of"
                        + " fixture.ArenaLate -> fixture.p.P#level -(provides fixture.Level)-> fixture.c.C#use");
    }

    @Test
    void aProviderWhoseValueAnnotationsModuleIsAbsentFailsBeforeAnyFactoryRuns() {
        var base = base();
        var level = compile("level", List.of(), value("Level", "int"));
        var provider = compile("provider", List.of(base, level), host("fixture.p.P", """
                @Arena @Level int level() { return 1; }
                """));

        assertFailsBeforeAnyFactory(
                List.of(base, provider),
                "System fixture.p.P#level uses value fixture.Level, which has no descriptor: its annotation's module"
                        + " is absent, or was compiled without ecs-processor");
    }

    @Test
    void aConsumerWhoseValueAnnotationsModuleIsAbsentFailsBeforeAnyFactoryRuns() {
        var base = base();
        var level = compile("level", List.of(), value("Level", "int"));
        var consumer =
                compile("consumer", List.of(base, level), host("fixture.c.C", "@Arena void use(@Level int level) {}"));

        assertFailsBeforeAnyFactory(
                List.of(base, consumer),
                "System fixture.c.C#use uses value fixture.Level, which has no descriptor: its annotation's module is"
                        + " absent, or was compiled without ecs-processor");
    }

    // The group, its later phase and the given value annotations, in one module.
    private Path base(JavaFileObject... values) {
        var sources = new ArrayList<>(List.of(ARENA, ARENA_LATE));
        sources.addAll(List.of(values));
        return compile("base", List.of(), sources.toArray(JavaFileObject[]::new));
    }

    private Path compile(String name, List<Path> classPath, JavaFileObject... sources) {
        var compilation = IsolatedFixture.compile(classPath, sources);
        assertThat(compilation).succeeded().hadNoWarnings();
        return IsolatedFixture.write(compilation, directory.resolve(name));
    }

    private static void assertFailsEngineBuild(List<Path> classes, String message) {
        IsolatedFixture.run(
                classes,
                injector -> assertThatThrownBy(() -> injector.getInstance(Engine.class))
                        .isInstanceOf(IllegalStateException.class)
                        .hasMessage(message));
    }

    // The engine-build check comes first: no host constructor runs, and no class of the absent module is loaded.
    private static void assertFailsBeforeAnyFactory(List<Path> classes, String message) {
        IsolatedFixture.run(classes, injector -> {
            assertThatThrownBy(() -> injector.getInstance(Engine.class))
                    .isExactlyInstanceOf(IllegalStateException.class)
                    .hasMessage(message)
                    .hasNoCause();
            assertThat(injector.getInstance(Recorder.class).entries()).isEmpty();
        });
    }

    // Builds an engine over the fixtures, ticks fixture.Arena once, and returns what was recorded.
    private static List<String> tick(List<Path> classes) {
        var entries = new ArrayList<String>();
        IsolatedFixture.run(classes, injector -> {
            var engine = injector.getInstance(Engine.class);
            engine.systems(IsolatedFixture.load("fixture.Arena").asSubclass(Annotation.class))
                    .tick(1);
            entries.addAll(injector.getInstance(Recorder.class).entries());
        });
        return entries;
    }

    private static JavaFileObject value(String name, String type) {
        return TestCompiler.source("fixture." + name, """
                package fixture;

                import be.imgn.ecs.ValueAnnotation;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Target;

                @ValueAnnotation(%s.class)
                @Target({ElementType.METHOD, ElementType.PARAMETER})
                public @interface %s {}
                """.formatted(type, name));
    }

    // A host recording its construction, with the given systems.
    private static JavaFileObject host(String binaryName, String systems) {
        var dot = binaryName.lastIndexOf('.');
        var name = binaryName.substring(dot + 1);
        return TestCompiler.source(binaryName, """
                package %s;

                import be.imgn.ecs.tests.ordering.Recorder;
                import be.imgn.inject.Inject;
                import fixture.*;
                import org.jspecify.annotations.Nullable;

                public final class %s {
                    private final Recorder recorder;

                    @Inject
                    public %s(Recorder recorder) {
                        this.recorder = recorder;
                        recorder.add("%s.new");
                    }

                    %s
                }
                """.formatted(binaryName.substring(0, dot), name, name, name, systems));
    }
}
