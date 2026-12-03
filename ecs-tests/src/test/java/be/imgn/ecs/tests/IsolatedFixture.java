package be.imgn.ecs.tests;

import be.imgn.ecs.processor.EcsProcessor;
import be.imgn.gaia.processing.testing.Compilation;
import be.imgn.gaia.processing.testing.TestCompiler;
import be.imgn.inject.Injector;
import be.imgn.inject.processor.InjectProcessor;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import javax.tools.JavaFileObject;

/// Compiles fixtures that cannot sit in the module's sources, with both processors, and runs an injector over them.
///
/// A component whose constructor throws would fail every injector of the module, so such fixtures are compiled
/// here and loaded by their own class loader: inject finds factories with `ServiceLoader.load(Factory.class)`,
/// which uses the thread's context class loader.
final class IsolatedFixture {

    /// The options of the module's own compilation: generated code compiles without a warning.
    private static final String[] OPTIONS = {"-Xlint:all,-processing", "-Werror"};

    private static final String CLASS_OUTPUT = "/CLASS_OUTPUT/";

    private IsolatedFixture() {}

    /// Compiles sources with `EcsProcessor` and `InjectProcessor`.
    static Compilation compile(JavaFileObject... sources) {
        return TestCompiler.javac()
                .withProcessors(new EcsProcessor(), new InjectProcessor())
                .withOptions(OPTIONS)
                .compile(sources);
    }

    /// Writes the class output of a compilation (classes and service files) to a directory.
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

    /// Creates an injector over the module's classes and a fixture's, and hands it to an action.
    static void run(Path classes, Consumer<Injector> action) {
        var thread = Thread.currentThread();
        var previous = thread.getContextClassLoader();
        try (var loader = new URLClassLoader(new URL[] {url(classes)}, IsolatedFixture.class.getClassLoader())) {
            thread.setContextClassLoader(loader);
            try (var injector = Injector.create()) {
                action.accept(injector);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            thread.setContextClassLoader(previous);
        }
    }

    private static URL url(Path directory) {
        try {
            return directory.toUri().toURL();
        } catch (MalformedURLException e) {
            throw new IllegalArgumentException(e);
        }
    }
}
