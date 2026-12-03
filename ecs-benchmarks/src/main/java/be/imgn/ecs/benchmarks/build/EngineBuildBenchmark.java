package be.imgn.ecs.benchmarks.build;

import static java.util.Objects.requireNonNull;

import be.imgn.ecs.Engine;
import be.imgn.inject.Injector;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/// Engine build and injector creation (milestone 1, setup times, no gate): the first `Injector.create()` of a JVM,
/// and the first `getInstance(Engine.class)` of an injector, over a fixture of the `ecs-tests` fixture's shape
/// (eight components of every shape, seven systems in one group). Each fork measures one cold call, as an
/// application pays it at startup; the injector sees only the runtime's and the fixture's factories
/// ([FixtureLoader]).
@BenchmarkMode(Mode.SingleShotTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Fork(
        value = 10,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 0)
@Measurement(iterations = 1)
public class EngineBuildBenchmark {

    /// Creates the benchmark; called by JMH.
    public EngineBuildBenchmark() {}

    /// Creates an injector over the fixture.
    ///
    /// @param fixture the fixture's class loader
    /// @param created where the injector is kept, to be closed after the call
    /// @return the injector
    @Benchmark
    public Injector createInjector(Fixture fixture, Created created) {
        var injector = fixture.createInjector();
        created.injector = injector;
        return injector;
    }

    /// Builds the fixture's engine: its world, its systems and their matching.
    ///
    /// @param prepared an injector created before the call
    /// @return the engine
    @Benchmark
    public Engine buildEngine(Prepared prepared) {
        return requireNonNull(prepared.injector, "injector").getInstance(Engine.class);
    }

    /// The class loader that lists the fixture's factories only, created once per fork.
    @State(Scope.Benchmark)
    public static class Fixture {
        private ClassLoader loader = Fixture.class.getClassLoader();

        /// Creates the state; called by JMH.
        public Fixture() {}

        /// Creates the class loader.
        ///
        /// @throws IOException if the factories cannot be listed
        @Setup
        public void setUp() throws IOException {
            loader = new FixtureLoader(Fixture.class.getClassLoader());
        }

        Injector createInjector() {
            var thread = Thread.currentThread();
            var previous = thread.getContextClassLoader();
            thread.setContextClassLoader(loader);
            try {
                return Injector.create();
            } finally {
                thread.setContextClassLoader(previous);
            }
        }
    }

    /// The injector `createInjector` created, closed after the call.
    @State(Scope.Benchmark)
    public static class Created {
        private @Nullable Injector injector;

        /// Creates the state; called by JMH.
        public Created() {}

        /// Closes the injector.
        @TearDown(Level.Invocation)
        public void tearDown() {
            if (injector != null) {
                injector.close();
                injector = null;
            }
        }
    }

    /// An injector created before each `buildEngine` call and closed after it.
    @State(Scope.Benchmark)
    public static class Prepared {
        private @Nullable Injector injector;

        /// Creates the state; called by JMH.
        public Prepared() {}

        /// Creates the injector.
        ///
        /// @param fixture the fixture's class loader
        @Setup(Level.Invocation)
        public void setUp(Fixture fixture) {
            injector = fixture.createInjector();
        }

        /// Closes the injector.
        @TearDown(Level.Invocation)
        public void tearDown() {
            if (injector != null) {
                injector.close();
                injector = null;
            }
        }
    }
}
