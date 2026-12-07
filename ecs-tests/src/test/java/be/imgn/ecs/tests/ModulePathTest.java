package be.imgn.ecs.tests;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.World;
import be.imgn.ecs.processor.EcsProcessor;
import be.imgn.ecs.testing.TestEngine;
import be.imgn.inject.Injector;
import be.imgn.inject.processor.InjectProcessor;
import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.lang.module.ModuleDescriptor;
import java.lang.module.ModuleFinder;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;
import org.assertj.core.api.Assertions;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/// Components and the systems using them in two named modules, compiled with both processors, their factories
/// declared in their module descriptors, run in a child JVM on the module path with `ecs`, `ecs-testing` and their
/// dependencies, without reflection or opened packages; then the components module recompiled to another layout
/// under the systems module compiled against the first.
///
/// Both modules export the packages holding their components and hosts, whose generated public classes use `ecs`'s
/// and inject's types: each module therefore `requires transitive be.imgn.ecs` (javac's exports lint).
class ModulePathTest {

    private static final String CORE = "game.core";
    private static final String PHYSICS = "game.physics";

    private static final String POSITION = """
            package game.core;

            import be.imgn.ecs.Component;

            @Component
            public interface Position {
                float x();

                void x(float x);

                float y();

                void y(float y);
            }
            """;
    private static final String VELOCITY = """
            package game.core;

            import be.imgn.ecs.Component;

            @Component
            public class Velocity {
                public float dx;
                public float dy;

                public Velocity() {}
            }
            """;
    private static final String VELOCITY_CHANGED = """
            package game.core;

            import be.imgn.ecs.Component;

            @Component
            public class Velocity {
                public float dx;
                public float dy;
                public float drag;

                public Velocity() {}
            }
            """;
    private static final String MOVEMENT = """
            package game.physics;

            import be.imgn.ecs.Delta;
            import be.imgn.ecs.OnAdd;
            import be.imgn.ecs.Read;
            import be.imgn.ecs.Update;
            import be.imgn.inject.Inject;
            import be.imgn.inject.Singleton;
            import game.core.Position;
            import game.core.Velocity;

            @Singleton
            public final class Movement {
                private int placed;

                @Inject
                public Movement() {}

                public int placed() {
                    return placed;
                }

                @Update
                void move(Position position, @Read Velocity velocity, @Delta float delta) {
                    position.x(position.x() + velocity.dx * delta);
                    position.y(position.y() + velocity.dy * delta);
                }

                @OnAdd
                void arrived(@Read Velocity velocity) {
                    placed++;
                }
            }
            """;
    private static final String MAIN = """
            package game.physics;

            import static be.imgn.ecs.testing.EcsAssertions.assertThat;

            import be.imgn.ecs.Engine;
            import be.imgn.ecs.Update;
            import be.imgn.ecs.World;
            import be.imgn.ecs.testing.TestEngine;
            import be.imgn.inject.Injector;
            import game.core.Position;
            import game.core.Velocity;

            public final class Main {
                private Main() {}

                public static void main(String[] arguments) {
                    try (var injector = Injector.create()) {
                        var engine = injector.getInstance(Engine.class);
                        var world = engine.world();
                        var entity = place(world);
                        engine.systems(Update.class).tick(0.5f);
                        var position = world.newValue(Position.class);
                        world.store(Position.class).read(entity, position);
                        System.out.println("engine " + position.x() + " " + position.y() + " "
                                + world.entityCount() + " " + Main.class.getModule().getName() + " "
                                + Position.class.getModule().getName() + " " + World.class.getModule().getName()
                                + " observed " + injector.getInstance(Movement.class).placed());
                    }
                    try (var test = TestEngine.builder().hosts(Movement.class).build()) {
                        var entity = place(test.world());
                        test.tick(Update.class, 0.5f);
                        assertThat(test).hasEntityCount(1).entity(entity).isAlive().has(Position.class, Velocity.class)
                                .component(Position.class).extracting(Position::x).isEqualTo(1f);
                        System.out.println("test engine passed "
                                + TestEngine.class.getModule().getName());
                    }
                }

                private static long place(World world) {
                    var entity = world.create();
                    world.add(entity, world.newValue(Position.class));
                    var velocity = new Velocity();
                    velocity.dx = 2;
                    velocity.dy = -4;
                    world.add(entity, velocity);
                    return entity;
                }
            }
            """;

    @TempDir
    private Path directory;

    // The module path of the runtime: ecs, ecs-testing and their dependencies, found by a class of each on the
    // test's class path.
    private static List<Path> runtime() {
        return Stream.of(
                        World.class.getName(),
                        TestEngine.class.getName(),
                        Injector.class.getName(),
                        "be.imgn.gaia.core.base.Preconditions",
                        Nullable.class.getName(),
                        "com.google.errorprone.annotations.CanIgnoreReturnValue",
                        Assertions.class.getName())
                .map(ModulePathTest::location)
                .distinct()
                .toList();
    }

    @Test
    void modulesBuildAndTickAnEngineAndATestEngineInAChildJvm() throws Exception {
        var runtime = runtime();
        var core = module(CORE, "core", List.of(POSITION, VELOCITY), runtime, "requires transitive be.imgn.ecs;");
        var physics = physics(runtime, core);

        var run = java(runtime, core, physics);

        assertThat(run.exit()).as(run.output()).isZero();
        assertThat(run.output())
                .contains("engine 1.0 -2.0 1 game.physics game.core be.imgn.ecs observed 1")
                .contains("test engine passed be.imgn.ecs.testing");
    }

    @Test
    void aComponentsModuleRecompiledToAnotherLayoutFailsEngineBuildNamingTheSystemsModule() throws Exception {
        var runtime = runtime();
        var core = module(CORE, "core", List.of(POSITION, VELOCITY), runtime, "requires transitive be.imgn.ecs;");
        var physics = physics(runtime, core);
        var changed = module(
                CORE, "core-changed", List.of(POSITION, VELOCITY_CHANGED), runtime, "requires transitive be.imgn.ecs;");

        var run = java(runtime, changed, physics);

        assertThat(run.exit()).as(run.output()).isNotZero();
        assertThat(run.output())
                .contains("game.physics.Movement.move (module game.physics) was compiled against component"
                        + " game.core.Velocity with layout 0x")
                .contains("recompile game.physics");
    }

    @Test
    void aModuleExportingGeneratedClassesWithoutRequiringEcsTransitivelyFailsTheExportsLint() throws IOException {
        var source = directory.resolve("plain-src");
        write(source.resolve("game/core/Position.java"), POSITION);

        var log = javac(directory.resolve("plain"), source, runtime(), CORE, "requires be.imgn.ecs;", "");

        assertThat(log).contains("[exports]").contains("be.imgn.ecs");
    }

    @Test
    void theDescriptorsExportTheirApiAndOpenNothing() {
        var ecs = descriptor(World.class, "be.imgn.ecs");
        var testing = descriptor(TestEngine.class, "be.imgn.ecs.testing");

        assertThat(ecs.exports())
                .extracting(ModuleDescriptor.Exports::source)
                .containsExactlyInAnyOrder("be.imgn.ecs", "be.imgn.ecs.spi");
        assertThat(ecs.exports()).allMatch(export -> !export.isQualified());
        assertThat(ecs.opens()).isEmpty();
        assertThat(ecs.isOpen()).isFalse();
        assertThat(testing.exports())
                .extracting(ModuleDescriptor.Exports::source)
                .containsExactly("be.imgn.ecs.testing");
        assertThat(testing.opens()).isEmpty();
        assertThat(testing.isOpen()).isFalse();
    }

    private Path physics(List<Path> runtime, Path core) throws IOException {
        var path = new ArrayList<>(runtime);
        path.add(core);
        return module(
                PHYSICS,
                "physics",
                List.of(MOVEMENT, MAIN),
                path,
                "requires transitive be.imgn.ecs;\n    requires be.imgn.ecs.testing;\n    requires game.core;");
    }

    private static ModuleDescriptor descriptor(Class<?> type, String name) {
        return ModuleFinder.of(location(type.getName()))
                .find(name)
                .orElseThrow()
                .descriptor();
    }

    // Compiles a module in two passes: inject-processor names the factories it generates, and the module declares
    // them in its descriptor once known, as inject-maven-plugin's register-factories goal would.
    private Path module(String name, String output, List<String> sources, List<Path> modulePath, String requires)
            throws IOException {
        var source = directory.resolve(output + "-src");
        for (var text : sources) {
            var packageName = text.substring("package ".length(), text.indexOf(';'));
            var typeStart =
                    text.indexOf(" class ") >= 0 ? text.indexOf(" class ") + 7 : text.indexOf(" interface ") + 11;
            var typeName = text.substring(typeStart, text.indexOf(' ', typeStart));
            write(source.resolve(packageName.replace('.', '/')).resolve(typeName + ".java"), text);
        }
        var first = compile(directory.resolve(output + "-first"), source, modulePath, name, requires, "");
        var factories = new ArrayList<String>();
        try (var files = Files.walk(first)) {
            files.filter(file -> file.getFileName().toString().endsWith("$$Factory.class"))
                    .map(file -> first.relativize(file).toString())
                    .map(file ->
                            file.substring(0, file.length() - ".class".length()).replace(File.separatorChar, '.'))
                    .sorted()
                    .forEach(factories::add);
        }
        assertThat(factories).isNotEmpty();
        return compile(
                directory.resolve(output),
                source,
                modulePath,
                name,
                requires,
                "provides be.imgn.inject.context.Factory with\n            " + String.join(",\n            ", factories)
                        + ";\n");
    }

    private static Path compile(
            Path output, Path sources, List<Path> modulePath, String name, String requires, String provides)
            throws IOException {
        var log = javac(output, sources, modulePath, name, requires, provides);
        assertThat(log).as(log).isNull();
        return output;
    }

    // Compiles a module with both processors; returns null on success, else the log and diagnostics.
    private static @Nullable String javac(
            Path output, Path sources, List<Path> modulePath, String name, String requires, String provides)
            throws IOException {
        write(
                sources.resolve("module-info.java"),
                "module " + name + " {\n    " + requires + "\n\n    exports " + name + ";\n\n    " + provides + "}\n");
        Files.createDirectories(output);
        var generated = Files.createDirectories(output.resolveSibling(output.getFileName() + "-generated"));
        var compiler = ToolProvider.getSystemJavaCompiler();
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        var log = new StringWriter();
        try (var files = compiler.getStandardFileManager(diagnostics, null, UTF_8);
                var walk = Files.walk(sources)) {
            var units = files.getJavaFileObjectsFromPaths(
                    walk.filter(path -> path.toString().endsWith(".java")).toList());
            var options = List.of(
                    "--module-path",
                    join(modulePath),
                    "-d",
                    output.toString(),
                    "-s",
                    generated.toString(),
                    "-Xlint:all,-processing",
                    "-Werror");
            var task = compiler.getTask(log, files, diagnostics, options, null, units);
            task.setProcessors(List.of(new EcsProcessor(), new InjectProcessor()));
            return task.call() ? null : log + diagnostics.getDiagnostics().toString();
        }
    }

    // Runs game.physics's main class in a child JVM of the running JDK, on the module path only.
    private static Run java(List<Path> runtime, Path core, Path physics) throws IOException, InterruptedException {
        var java = ProcessHandle.current().info().command().orElseThrow();
        var path = new ArrayList<>(runtime);
        path.add(core);
        path.add(physics);
        var process = new ProcessBuilder(java, "--module-path", join(path), "--module", PHYSICS + "/game.physics.Main")
                .redirectErrorStream(true)
                .start();
        var output = new String(process.getInputStream().readAllBytes(), UTF_8);
        assertThat(process.waitFor(60, TimeUnit.SECONDS)).isTrue();
        return new Run(process.exitValue(), output);
    }

    private static String join(List<Path> paths) {
        return paths.stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator));
    }

    private static void write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private static Path location(String binaryName) {
        try {
            var type = Class.forName(binaryName, false, ModulePathTest.class.getClassLoader());
            return Path.of(
                    type.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (ClassNotFoundException | URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private record Run(int exit, String output) {}
}
