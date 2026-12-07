package be.imgn.ecs.processor;

import be.imgn.gaia.processing.testing.Compilation;
import be.imgn.gaia.processing.testing.CompilationAssert;
import be.imgn.gaia.processing.testing.TestCompiler;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import javax.tools.JavaFileObject;

/// Compiles test fixtures with `EcsProcessor`, together with stubs of the `ecs` annotations and SPI types the
/// fixtures and the generated code use.
final class Fixtures {

    /// The options of every compilation: generated code must compile without a warning.
    static final List<String> OPTIONS = List.of("-Xlint:all,-processing", "-Werror");

    private static final String CLASS_OUTPUT = "/CLASS_OUTPUT/";

    private static final List<String> STUBS = List.of(
            "be.imgn.ecs.After",
            "be.imgn.ecs.Added",
            "be.imgn.ecs.AspectAnnotation",
            "be.imgn.ecs.Before",
            "be.imgn.ecs.Changed",
            "be.imgn.ecs.Commands",
            "be.imgn.ecs.Component",
            "be.imgn.ecs.Cursor",
            "be.imgn.ecs.Delta",
            "be.imgn.ecs.EntityId",
            "be.imgn.ecs.EntityRef",
            "be.imgn.ecs.Flush",
            "be.imgn.ecs.GroupingAnnotation",
            "be.imgn.ecs.OnAdd",
            "be.imgn.ecs.OnCreate",
            "be.imgn.ecs.OnDestroy",
            "be.imgn.ecs.OnRemove",
            "be.imgn.ecs.OnTargetDestroyed",
            "be.imgn.ecs.Interval",
            "be.imgn.ecs.PhaseAnnotation",
            "be.imgn.ecs.Query",
            "be.imgn.ecs.Read",
            "be.imgn.ecs.Relation",
            "be.imgn.ecs.RelationStore",
            "be.imgn.ecs.Standalone",
            "be.imgn.ecs.Reads",
            "be.imgn.ecs.Writes",
            "be.imgn.ecs.Parallel",
            "be.imgn.ecs.Store",
            "be.imgn.ecs.ValueAnnotation",
            "be.imgn.ecs.With",
            "be.imgn.ecs.WithAny",
            "be.imgn.ecs.Without",
            "be.imgn.ecs.World",
            "be.imgn.ecs.spi.ColumnKind",
            "be.imgn.ecs.spi.Columns",
            "be.imgn.ecs.spi.ComponentDescriptor",
            "be.imgn.ecs.spi.Cursors",
            "be.imgn.ecs.spi.EngineContext",
            "be.imgn.ecs.spi.EventBatch",
            "be.imgn.ecs.spi.GeneratedObserver",
            "be.imgn.ecs.spi.GeneratedSystem",
            "be.imgn.ecs.spi.LayoutUse",
            "be.imgn.ecs.spi.MemberInfo",
            "be.imgn.ecs.spi.ObserverEvent",
            "be.imgn.ecs.spi.ObserverInfo",
            "be.imgn.ecs.spi.OrderingConstraint",
            "be.imgn.ecs.spi.PhaseDescriptor",
            "be.imgn.ecs.spi.Queries",
            "be.imgn.ecs.spi.Stamps",
            "be.imgn.ecs.spi.FieldKind",
            "be.imgn.ecs.spi.SerializedField",
            "be.imgn.ecs.spi.SnapshotInput",
            "be.imgn.ecs.spi.Snapshots",
            "be.imgn.ecs.spi.StoreSupport",
            "be.imgn.ecs.spi.SystemContribution",
            "be.imgn.ecs.spi.SystemInfo",
            "be.imgn.ecs.spi.SystemAccess",
            "be.imgn.ecs.spi.Table",
            "be.imgn.ecs.spi.BooleanValue",
            "be.imgn.ecs.spi.ByteValue",
            "be.imgn.ecs.spi.ShortValue",
            "be.imgn.ecs.spi.CharValue",
            "be.imgn.ecs.spi.IntValue",
            "be.imgn.ecs.spi.LongValue",
            "be.imgn.ecs.spi.FloatValue",
            "be.imgn.ecs.spi.DoubleValue",
            "be.imgn.ecs.spi.ObjectValue",
            "be.imgn.ecs.spi.ValueDescriptor",
            "be.imgn.ecs.spi.ValueUse");

    private Fixtures() {}

    /// Returns the stubs, as sources.
    static List<JavaFileObject> stubs() {
        return STUBS.stream().map(name -> TestCompiler.source(name, stub(name))).toList();
    }

    /// Returns the text of a stub.
    static String stub(String name) {
        var path = "/stubs/" + name.replace('.', '/') + ".java";
        try (var in = Objects.requireNonNull(Fixtures.class.getResourceAsStream(path), path)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /// Compiles sources with the stubs, `EcsProcessor` and the options.
    static Compilation compile(JavaFileObject... sources) {
        return compile(OPTIONS, sources);
    }

    /// Compiles sources with the stubs, `EcsProcessor` and given options.
    static Compilation compile(List<String> options, JavaFileObject... sources) {
        var all = new ArrayList<>(stubs());
        all.addAll(Arrays.asList(sources));
        return TestCompiler.javac()
                .withProcessors(new EcsProcessor())
                .withOptions(options.toArray(String[]::new))
                .compile(all);
    }

    /// Compiles sources with the stubs and the options, without `EcsProcessor`.
    static Compilation compileWithoutProcessor(JavaFileObject... sources) {
        var all = new ArrayList<>(stubs());
        all.addAll(Arrays.asList(sources));
        return TestCompiler.javac().withOptions(OPTIONS.toArray(String[]::new)).compile(all);
    }

    /// Returns a source.
    static JavaFileObject source(String qualifiedName, String text) {
        return TestCompiler.source(qualifiedName, text);
    }

    /// Returns the number, from 1, of the first line of a text that contains a marker.
    static int lineOf(String text, String marker) {
        var lines = text.lines().toList();
        for (int index = 0; index < lines.size(); index++) {
            if (lines.get(index).contains(marker)) {
                return index + 1;
            }
        }
        throw new IllegalArgumentException("No line contains " + marker);
    }

    /// Compiles sources and asserts that the compilation failed with one error, containing a message, on the first
    /// line of a source text that contains a marker.
    static void assertOneError(String message, String text, String marker, JavaFileObject... sources) {
        assertOneError(OPTIONS, message, text, marker, sources);
    }

    /// Compiles sources with given options and asserts that the compilation failed with one error, containing a
    /// message, on the first line of a source text that contains a marker.
    static void assertOneError(
            List<String> options, String message, String text, String marker, JavaFileObject... sources) {
        var compilation = compile(options, sources);
        CompilationAssert.assertThat(compilation).hadErrorContaining(message).onLine(lineOf(text, marker));
        CompilationAssert.assertThat(compilation).hadErrorCount(1);
    }

    /// Writes the class files a compilation generated to a directory, and returns the options that put it on the
    /// class path of another compilation, before the class path of the tests, with the options of every
    /// compilation.
    static List<String> classPathOf(Compilation compilation, Path directory) {
        write(compilation, directory);
        var options = new ArrayList<>(OPTIONS);
        options.add("-classpath");
        options.add(directory + File.pathSeparator + System.getProperty("java.class.path"));
        return options;
    }

    /// Writes the class files a compilation generated to a directory, and returns the directory.
    static Path write(Compilation compilation, Path directory) {
        for (var file : compilation.generatedFiles()) {
            var name = file.getName();
            if (name.startsWith(CLASS_OUTPUT)) {
                var target = directory.resolve(name.substring(CLASS_OUTPUT.length()));
                try (var in = file.openInputStream()) {
                    Files.createDirectories(target.getParent());
                    Files.write(target, in.readAllBytes());
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
        }
        return directory;
    }

    /// Returns the text of a generated source file.
    static String generated(Compilation compilation, String qualifiedName) {
        try {
            return compilation
                    .generatedSourceFile(qualifiedName)
                    .orElseThrow(() -> new AssertionError("Not generated: " + qualifiedName + "\n" + compilation))
                    .getCharContent(true)
                    .toString();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
