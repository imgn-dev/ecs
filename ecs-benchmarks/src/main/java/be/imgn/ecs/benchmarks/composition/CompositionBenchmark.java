package be.imgn.ecs.benchmarks.composition;

import static java.util.Objects.requireNonNull;

import be.imgn.ecs.Engine;
import be.imgn.ecs.EngineConfig;
import be.imgn.inject.Injector;
import com.sun.management.ThreadMXBean;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/// Engine build over 100 hosts of three systems each (milestone 13, reported only): the first `getInstance(Engine)` of
/// an injector that sees only the runtime's and the hosts' factories, without filters (`none`) or with a host filter
/// keeping half the hosts and a group filter (`filtered`). Each fork measures one cold build, as an application pays
/// it at startup; [#allocatedBytes(boolean)] gives the bytes one build allocates.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.SingleShotTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Fork(
        value = 5,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 0)
@Measurement(iterations = 1)
public class CompositionBenchmark {

    @Param({"none", "filtered"})
    private String filters = "none";

    private @Nullable Injector injector;

    /// Creates the benchmark; called by JMH.
    public CompositionBenchmark() {}

    /// Creates the injector before the build.
    ///
    /// @throws IOException if the factories cannot be listed
    @Setup(Level.Invocation)
    public void setUp() throws IOException {
        injector = injector("filtered".equals(filters));
    }

    /// Closes the injector after the build.
    @TearDown(Level.Invocation)
    public void tearDown() {
        if (injector != null) {
            injector.close();
            injector = null;
        }
    }

    /// Builds the engine: the hosts' systems, their checks and their order.
    ///
    /// @return the engine
    @Benchmark
    public Engine buildEngine() {
        return requireNonNull(injector, "injector").getInstance(Engine.class);
    }

    /// Returns the bytes the calling thread allocates building one engine, after a first build has loaded the classes.
    ///
    /// @param filtered whether the engine is built with the filters
    /// @return the bytes allocated
    /// @throws IOException if the factories cannot be listed
    public static long allocatedBytes(boolean filtered) throws IOException {
        var threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        try (var warm = injector(filtered)) {
            warm.getInstance(Engine.class);
        }
        try (var measured = injector(filtered)) {
            var before = threads.getCurrentThreadAllocatedBytes();
            measured.getInstance(Engine.class);
            return threads.getCurrentThreadAllocatedBytes() - before;
        }
    }

    static Injector injector(boolean filtered) throws IOException {
        var loader = new CompositionLoader(CompositionBenchmark.class.getClassLoader());
        var thread = Thread.currentThread();
        var previous = thread.getContextClassLoader();
        thread.setContextClassLoader(loader);
        try {
            var builder = Injector.builder();
            if (filtered) {
                builder.bind(
                        EngineConfig.class,
                        EngineConfig.defaults()
                                .hostFilter(host -> host.getSimpleName().hashCode() % 2 == 0)
                                .groupFilter(group -> group == Composed.class));
            }
            return builder.build();
        } finally {
            thread.setContextClassLoader(previous);
        }
    }
}
