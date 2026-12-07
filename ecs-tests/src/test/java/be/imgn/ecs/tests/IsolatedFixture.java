package be.imgn.ecs.tests;

import be.imgn.ecs.World;
import be.imgn.ecs.processor.EcsProcessor;
import be.imgn.gaia.processing.testing.Compilation;
import be.imgn.gaia.processing.testing.TestCompiler;
import be.imgn.inject.Injector;
import be.imgn.inject.processor.InjectProcessor;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.annotation.processing.Processor;
import javax.tools.JavaFileObject;

/// Compiles fixtures that cannot sit in the module's sources, with both processors, and runs an injector over them.
///
/// A component whose constructor throws would fail every injector of the module, so such fixtures are compiled here
/// and loaded by their own class loader: inject finds factories with `ServiceLoader.load(Factory.class)`, which
/// uses the thread's context class loader. Separately compiled modules are compiled against the class directories of
/// others, and loaded together, in a given order, or with some of them absent. In the isolated mode, a fixture is
/// loaded alone, in a loader of its own, so separately compiled versions of one component meet in no class loader.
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

    /// Creates an injector over a fixture alone, in a class loader of its own, and returns what an action computes
    /// with it.
    ///
    /// The loader loads the classes of the fixture's class directories child-first, so a fixture class sharing
    /// a binary name with a class of the module (the shared `Health`) is still the fixture's version; and it
    /// answers the inject factory service with the fixture's entries and those of the `ecs` runtime only, so the
    /// injector sees the fixture and none of the module's own hosts and components. It is the thread's context
    /// class loader while the action runs (inject finds factories with `ServiceLoader.load(Factory.class)`),
    /// restored afterwards. The action reaches the fixture through `ecs`'s interfaces and a
    /// [#scenario(String)] of the fixture.
    static <T> T isolated(List<Path> classes, Function<Injector, T> action) {
        return isolated(classes, Map.of(), action);
    }

    /// As [#isolated(List, Function)], with properties set on the injector, which its conditions read before
    /// system properties.
    static <T> T isolated(List<Path> classes, Map<String, String> properties, Function<Injector, T> action) {
        var thread = Thread.currentThread();
        var previous = thread.getContextClassLoader();
        var urls = classes.stream().map(IsolatedFixture::url).toArray(URL[]::new);
        try (var loader = new IsolatedLoader(urls, IsolatedFixture.class.getClassLoader())) {
            thread.setContextClassLoader(loader);
            try (var injector = Injector.builder().properties(properties).build()) {
                return action.apply(injector);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            thread.setContextClassLoader(previous);
        }
    }

    /// Creates a fixture's scenario, a class implementing `BiFunction<Injector, String, String>` with a public
    /// no-argument constructor, through the thread's context class loader, inside an action of `run` or `isolated`:
    /// the scenario runs a named step over the fixture's injector and describes what it found.
    static BiFunction<Injector, String, String> scenario(String binaryName) {
        Object scenario;
        Method apply;
        try {
            scenario = load(binaryName).getConstructor().newInstance();
            apply = BiFunction.class.getMethod("apply", Object.class, Object.class);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return (injector, step) -> {
            try {
                return String.valueOf(apply.invoke(scenario, injector, step));
            } catch (InvocationTargetException e) {
                if (e.getCause() instanceof RuntimeException cause) {
                    throw cause;
                }
                throw new IllegalStateException(e.getCause());
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        };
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

    /// Loads the classes of its own directories child-first, and answers the inject factory service with its own
    /// entries and those of the `ecs` runtime only.
    private static final class IsolatedLoader extends URLClassLoader {

        private static final String FACTORIES = "META-INF/services/be.imgn.inject.context.Factory";

        static {
            registerAsParallelCapable();
        }

        private final String runtime;

        IsolatedLoader(URL[] urls, ClassLoader parent) {
            super(urls, parent);
            runtime = World.class
                    .getProtectionDomain()
                    .getCodeSource()
                    .getLocation()
                    .toString();
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                var loaded = findLoadedClass(name);
                if (loaded == null && findResource(name.replace('.', '/') + ".class") != null) {
                    loaded = findClass(name);
                }
                if (loaded == null) {
                    return super.loadClass(name, resolve);
                }
                if (resolve) {
                    resolveClass(loaded);
                }
                return loaded;
            }
        }

        @Override
        public Enumeration<URL> getResources(String name) throws IOException {
            if (!name.equals(FACTORIES)) {
                return super.getResources(name);
            }
            var resources = new ArrayList<>(Collections.list(findResources(name)));
            var parent = getParent();
            if (parent != null) {
                for (var url : Collections.list(parent.getResources(name))) {
                    var location = url.toString();
                    if (location.startsWith(runtime) || location.startsWith("jar:" + runtime + "!/")) {
                        resources.add(url);
                    }
                }
            }
            return Collections.enumeration(resources);
        }
    }
}
