package be.imgn.ecs.docs;

import static java.nio.charset.StandardCharsets.UTF_8;

import be.imgn.ecs.World;
import be.imgn.ecs.processor.EcsProcessor;
import be.imgn.inject.Injector;
import be.imgn.inject.processor.InjectProcessor;
import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;
import org.jspecify.annotations.Nullable;

/// Compiles the guide's examples that the build itself does not: the invalid examples, which must fail, and the
/// module examples, which need the module path. Both go through `ecs-processor` and `inject-processor` with the
/// parent's lint flags, `-Xlint:all -Werror`, and `-Xlint:-processing` as the build compiles the examples.
public final class Compilations {

    /// The source directory of the module examples, one directory per page and module.
    public static final Path MODULES = Path.of("src/test/resources/modules");

    private static final Path OUTPUT = Path.of("target/compilations");

    private Compilations() {}

    /// Compiles one source file against the test class path, as the build compiles the examples.
    ///
    /// @param file the source file
    /// @return the outcome
    public static Outcome onClassPath(Path file) {
        var output = output("class-path", file.getFileName().toString());
        return compile(List.of(file), output, List.of("-classpath", System.getProperty("java.class.path")));
    }

    /// Compiles a module example on the module path, `ecs` and what it reads beside it.
    ///
    /// @param page the page's example package name, such as `index`
    /// @param module the module's directory name under the page's directory
    /// @param edit a change applied to the module's `module-info.java` before compiling
    /// @return the outcome
    public static Outcome module(String page, String module, UnaryOperator<String> edit) {
        return compileModule(page, module, edit, page + "-" + module);
    }

    /// Compiles a module example as the `register-factories` goal of `inject-maven-plugin` leaves it: a second
    /// compilation adds a `provides` directive naming the factories the first one generated.
    ///
    /// @param page the page's example package name, such as `modularity`
    /// @param module the module's directory name under the page's directory
    /// @return the directory holding the compiled module
    public static Path withFactories(String page, String module) {
        var first = module(page, module, source -> source);
        if (!first.compiled()) {
            throw new IllegalStateException("The module example does not compile: " + first.errors());
        }
        var classes = OUTPUT.resolve("modules").resolve(page + "-" + module);
        List<String> factories;
        try (var walk = Files.walk(classes)) {
            factories = walk.map(file -> classes.relativize(file).toString())
                    .filter(name -> name.endsWith("$$Factory.class"))
                    .map(name ->
                            name.substring(0, name.length() - ".class".length()).replace(File.separatorChar, '.'))
                    .sorted()
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        var name = page + "-" + module + "-provides";
        var provides = "    provides be.imgn.inject.context.Factory with\n            "
                + String.join(",\n            ", factories) + ";\n}\n";
        var second =
                compileModule(page, module, source -> source.substring(0, source.lastIndexOf('}')) + provides, name);
        if (!second.compiled()) {
            throw new IllegalStateException("The module example does not compile: " + second.errors());
        }
        return OUTPUT.resolve("modules").resolve(name);
    }

    /// Returns the module path the module examples compile and run against: `ecs` and what it reads.
    ///
    /// @return the module path's entries
    public static List<Path> modulePath() {
        return Stream.of(
                        World.class.getName(),
                        Injector.class.getName(),
                        "be.imgn.gaia.core.base.Preconditions",
                        Nullable.class.getName(),
                        "com.google.errorprone.annotations.CanIgnoreReturnValue")
                .map(Compilations::location)
                .distinct()
                .toList();
    }

    private static Outcome compileModule(String page, String module, UnaryOperator<String> edit, String name) {
        var sources = output("module-sources", name);
        var root = MODULES.resolve(page).resolve(module);
        List<Path> files;
        try (var walk = Files.walk(root)) {
            files = new ArrayList<>();
            for (var file : walk.filter(Files::isRegularFile).toList()) {
                var copy = sources.resolve(root.relativize(file).toString());
                Files.createDirectories(copy.getParent());
                var content = Files.readString(file, UTF_8);
                Files.writeString(copy, file.endsWith("module-info.java") ? edit.apply(content) : content, UTF_8);
                files.add(copy);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        var modulePath = modulePath().stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator));
        return compile(files, output("modules", name), List.of("--module-path", modulePath));
    }

    private static Outcome compile(List<Path> files, Path output, List<String> path) {
        var compiler = ToolProvider.getSystemJavaCompiler();
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        var log = new StringWriter();
        try (var manager = compiler.getStandardFileManager(diagnostics, Locale.ROOT, UTF_8)) {
            var options = new ArrayList<>(path);
            options.addAll(List.of(
                    "-d",
                    output.toString(),
                    "-s",
                    Files.createDirectories(output.resolveSibling(output.getFileName() + "-generated"))
                            .toString(),
                    "-Xlint:all",
                    "-Werror",
                    "-Xlint:-processing"));
            var task = compiler.getTask(
                    log, manager, diagnostics, options, null, manager.getJavaFileObjectsFromPaths(files));
            task.setProcessors(List.of(new EcsProcessor(), new InjectProcessor()));
            var compiled = task.call();
            var errors = diagnostics.getDiagnostics().stream()
                    .filter(diagnostic -> diagnostic.getKind() != Diagnostic.Kind.NOTE
                            && diagnostic.getKind() != Diagnostic.Kind.OTHER)
                    .map(diagnostic -> diagnostic.getMessage(Locale.ROOT))
                    .toList();
            return new Outcome(compiled, errors);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Path output(String kind, String name) {
        try {
            var directory = OUTPUT.resolve(kind).resolve(name);
            if (Files.exists(directory)) {
                try (var walk = Files.walk(directory)) {
                    for (var file : walk.sorted((a, b) -> b.compareTo(a)).toList()) {
                        Files.delete(file);
                    }
                }
            }
            return Files.createDirectories(directory);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Path location(String binaryName) {
        try {
            var type = Class.forName(binaryName, false, Compilations.class.getClassLoader());
            return Path.of(
                    type.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (ClassNotFoundException | URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    /// The outcome of a compilation.
    ///
    /// @param compiled whether it succeeded
    /// @param errors the message of each error and warning, in the order reported
    public record Outcome(boolean compiled, List<String> errors) {}
}
