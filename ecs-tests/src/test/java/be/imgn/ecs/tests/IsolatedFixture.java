package be.imgn.ecs.tests;

import be.imgn.ecs.processor.EcsProcessor;
import be.imgn.gaia.processing.testing.Compilation;
import be.imgn.gaia.processing.testing.TestCompiler;
import be.imgn.inject.Injector;
import be.imgn.inject.processor.InjectProcessor;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.processing.Processor;
import javax.tools.JavaFileObject;

/// Compiles fixtures that cannot sit in the module's sources, with both processors, and runs an injector over them.
///
/// A component whose constructor throws would fail every injector of the module, so such fixtures are compiled here
/// and loaded by their own class loader: inject finds factories with `ServiceLoader.load(Factory.class)`, which
/// uses the thread's context class loader. Separately compiled modules are compiled against the class directories of
/// others, and loaded together, in a given order, or with some of them absent.
final class IsolatedFixture {

    /// The options of the module's own compilation: generated code compiles without a warning.
    private static final String[] OPTIONS = {"-Xlint:all,-processing", "-Werror"};

    private static final String CLASS_OUTPUT = "/CLASS_OUTPUT/";

    private IsolatedFixture() {}

    /// Compiles sources with `EcsProcessor` and `InjectProcessor`.
    static Compilation compile(JavaFileObject... sources) {
        return compile(List.of(), sources);
    }

    /// Compiles sources with `EcsProcessor` and `InjectProcessor`, against class directories put before the class
    /// path of the tests.
    static Compilation compile(List<Path> classPath, JavaFileObject... sources) {
        return javac(classPath, new Processor[] {new EcsProcessor(), new InjectProcessor()}, sources);
    }

    /// Compiles sources with `InjectProcessor` alone, as a module that does not run `ecs-processor`, against class
    /// directories put before the class path of the tests.
    static Compilation compileWithoutEcsProcessor(List<Path> classPath, JavaFileObject... sources) {
        return javac(classPath, new Processor[] {new InjectProcessor()}, sources);
    }

    private static Compilation javac(List<Path> classPath, Processor[] processors, JavaFileObject... sources) {
        var options = new ArrayList<>(List.of(OPTIONS));
        if (!classPath.isEmpty()) {
            var entries = new ArrayList<String>();
            for (var directory : classPath) {
                entries.add(directory.toString());
            }
            entries.add(System.getProperty("java.class.path"));
            options.add("-classpath");
            options.add(String.join(File.pathSeparator, entries));
        }
        return TestCompiler.javac()
                .withProcessors(processors)
                .withOptions(options.toArray(String[]::new))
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
        run(List.of(classes), action);
    }

    /// Creates an injector over the module's classes and the class directories of fixtures, searched in the given
    /// order, and hands it to an action, which finds the fixtures' classes through the thread's context class
    /// loader.
    static void run(List<Path> classes, Consumer<Injector> action) {
        var thread = Thread.currentThread();
        var previous = thread.getContextClassLoader();
        var urls = classes.stream().map(IsolatedFixture::url).toArray(URL[]::new);
        try (var loader = new URLClassLoader(urls, IsolatedFixture.class.getClassLoader())) {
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

    /// Loads a fixture's class through the thread's context class loader, inside an action of `run`.
    static Class<?> load(String binaryName) {
        try {
            return Class.forName(binaryName, true, Thread.currentThread().getContextClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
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
