package be.imgn.ecs.benchmarks.activation;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.SystemHandle;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.inject.Injector;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/// The fixed cost of a system's own tick (milestone 5, `SystemTickBenchmark`'s `ownTick` and `groupTick`, in a
/// class of their own so they do not run at every size of the per-entity cells): the own tick of an empty no-entity
/// standalone system, and the tick of a group holding only its twin. Gate: `ownTick` / `groupTick` ≥ 0.95.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class OwnTickBenchmark {

    private @Nullable Injector injector;
    private @Nullable SystemHandle<OwnTickHost> own;
    private SystemGroup group = Harness.NO_GROUP;

    /// Creates the benchmark; called by JMH.
    public OwnTickBenchmark() {}

    /// Builds the engine and looks the handle and the group up.
    @Setup
    public void setUp() {
        var injector = Injector.create();
        this.injector = injector;
        var engine = injector.getInstance(Engine.class);
        own = engine.system(OwnTickHost.class, "idle");
        group = engine.systems(OwnTickGroup.class);
    }

    /// Closes the injector.
    @TearDown
    public void tearDown() {
        if (injector != null) {
            injector.close();
            injector = null;
        }
    }

    /// The standalone system's own tick.
    @Benchmark
    public void ownTick() {
        if (own == null) {
            throw new IllegalStateException("The benchmark is not set up");
        }
        own.tick(DELTA);
    }

    /// The tick of the group holding only its twin.
    @Benchmark
    public void groupTick() {
        group.tick(DELTA);
    }
}
