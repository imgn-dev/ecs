package be.imgn.ecs.tests;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.World;
import be.imgn.ecs.processor.EcsProcessor;
import be.imgn.inject.Injector;
import be.imgn.inject.processor.InjectProcessor;
import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.lang.module.Configuration;
import java.lang.module.ModuleFinder;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/// `ChildOf` from the `ecs` jar in user code on the module path: a user module, compiled with both processors against
/// `ecs` on the module path, takes `Store<ChildOf>` and `RelationStore<ChildOf>` as a system parameter and between
/// ticks, and runs in a module layer of its own, `ecs` providing `ChildOf`'s factory.
class ChildOfModulePathTest {

    private static final String MODULE = "user.relations";

    private static final String CENSUS = """
            package user.relations;

            import be.imgn.ecs.ChildOf;
            import be.imgn.ecs.Read;
            import be.imgn.ecs.RelationStore;
            import be.imgn.ecs.Update;
            import be.imgn.inject.Inject;
            import be.imgn.inject.Singleton;

            @Singleton
            public final class Census {
                private long parent;
                private int counted;

                @Inject
                public Census() {}

                public void watch(long parent) {
                    this.parent = parent;
                }

                public int counted() {
                    return counted;
                }

                @Update
                void count(@Read RelationStore<ChildOf> children) {
                    counted = 0;
                    if (parent != 0L) {
                        for (long c = children.firstSource(parent); c != 0L; c = children.nextSource(c)) {
                            counted++;
                        }
                    }
                }
            }
            """;

    private static final String MAIN = """
            package user.relations;

            import be.imgn.ecs.ChildOf;
            import be.imgn.ecs.Engine;
            import be.imgn.ecs.RelationStore;
            import be.imgn.ecs.Store;
            import be.imgn.ecs.Update;
            import be.imgn.inject.Injector;

            public final class Main {
                private Main() {}

                public static String run() {
                    try (var injector = Injector.create()) {
                        var engine = injector.getInstance(Engine.class);
                        var world = engine.world();
                        Store<ChildOf> store = world.store(ChildOf.class);
                        RelationStore<ChildOf> children = world.relationStore(ChildOf.class);
                        var parent = world.create();
                        var childOf = new ChildOf();
                        childOf.parent = parent;
                        var first = world.create();
                        store.add(first, childOf);
                        var second = world.create();
                        world.add(second, childOf);
                        var walked = 0;
                        for (long c = children.firstSource(parent); c != 0L; c = children.nextSource(c)) {
                            walked++;
                        }
                        var census = injector.getInstance(Census.class);
                        census.watch(parent);
                        engine.systems(Update.class).tick(1);
                        world.destroy(parent);
                        return walked + " " + census.counted() + " " + world.isAlive(first) + " "
                                + world.isAlive(second) + " " + (children == store) + " "
                                + ChildOf.class.getModule().getName() + " " + Main.class.getModule().getName();
                    }
                }
            }
            """;

    @Test
    void childOfWorksInAUserModuleOnTheModulePath(@TempDir Path directory) throws Exception {
        // ecs and what it reads: inject, gaia-core and gaia-core's own dependencies, found by a class of each.
        var modulePath = Stream.of(
                        World.class.getName(),
                        Injector.class.getName(),
                        "be.imgn.gaia.core.base.Preconditions",
                        Nullable.class.getName(),
                        "com.google.errorprone.annotations.CanIgnoreReturnValue")
                .map(ChildOfModulePathTest::location)
                .distinct()
                .toList();
        var sources = directory.resolve("src");
        write(sources.resolve("user/relations/Census.java"), CENSUS);
        write(sources.resolve("user/relations/Main.java"), MAIN);

        // inject-processor names the factories it generates; the module declares them once known.
        var first = compile(directory.resolve("first"), sources, modulePath, "");
        String factories;
        try (var files = Files.list(first.resolve("user/relations"))) {
            factories = files.map(file -> file.getFileName().toString())
                    .filter(name -> name.endsWith("$$Factory.class"))
                    .map(name -> "user.relations." + name.substring(0, name.length() - ".class".length()))
                    .sorted()
                    .collect(Collectors.joining(",\n            "));
        }
        assertThat(factories).isNotEmpty();
        var classes = compile(
                directory.resolve("classes"),
                sources,
                modulePath,
                "provides be.imgn.inject.context.Factory with\n            " + factories + ";\n");

        var finderPath = new ArrayList<Path>();
        finderPath.add(classes);
        finderPath.addAll(modulePath);
        var boot = ModuleLayer.boot();
        Configuration configuration = boot.configuration()
                .resolveAndBind(ModuleFinder.of(finderPath.toArray(Path[]::new)), ModuleFinder.of(), Set.of(MODULE));
        var layer = boot.defineModulesWithOneLoader(configuration, ClassLoader.getPlatformClassLoader());
        var loader = layer.findLoader(MODULE);
        var thread = Thread.currentThread();
        var previous = thread.getContextClassLoader();
        String result;
        thread.setContextClassLoader(loader);
        try {
            result = (String)
                    loader.loadClass("user.relations.Main").getMethod("run").invoke(null);
        } finally {
            thread.setContextClassLoader(previous);
        }

        assertThat(layer.findModule("be.imgn.ecs")).isPresent();
        assertThat(result).isEqualTo("2 2 false false true be.imgn.ecs " + MODULE);
    }

    // The package is opened, not exported: the test reaches Main reflectively, and an exported package holding the
    // generated public classes would need `requires transitive be.imgn.ecs` (javac's exports lint).
    private static Path compile(Path output, Path sources, List<Path> modulePath, String provides) throws IOException {
        write(
                sources.resolve("module-info.java"),
                "module " + MODULE + " {\n    requires be.imgn.ecs;\n\n    opens " + MODULE + ";\n\n    " + provides
                        + "}\n");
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
                    modulePath.stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator)),
                    "-d",
                    output.toString(),
                    "-s",
                    generated.toString(),
                    "-Xlint:all,-processing",
                    "-Werror");
            var task = compiler.getTask(log, files, diagnostics, options, null, units);
            task.setProcessors(List.of(new EcsProcessor(), new InjectProcessor()));
            assertThat(task.call())
                    .as("%s%s", log, diagnostics.getDiagnostics())
                    .isTrue();
        }
        return output;
    }

    private static void write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private static Path location(String binaryName) {
        try {
            var type = Class.forName(binaryName, false, ChildOfModulePathTest.class.getClassLoader());
            return Path.of(
                    type.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (ClassNotFoundException | URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }
}
