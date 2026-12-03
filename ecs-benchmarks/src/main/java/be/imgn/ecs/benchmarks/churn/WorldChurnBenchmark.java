package be.imgn.ecs.benchmarks.churn;

import be.imgn.ecs.Engine;
import be.imgn.inject.Injector;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/// Structural changes between ticks (milestone 1, `WorldChurnBenchmark`, extended by milestone 2): over 100k
/// entities, one operation destroys an entity, creates one, adds two components and a tag. `generic` makes the adds
/// through `world.add`, the tag by its class; `typed` through the world's stores. No hand-written equivalent, so
/// neither naming of the harness applies, and no shape is compared. Gate: `typed` / `generic` ≥ 0.95.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class WorldChurnBenchmark {

    @Param({"100000"})
    private int entities;

    private @Nullable Injector injector;
    private @Nullable Churn churn;

    /// Creates the benchmark; called by JMH.
    public WorldChurnBenchmark() {}

    /// Builds the engine and the entities.
    @Setup
    public void setUp() {
        setUp(entities);
    }

    void setUp(int entities) {
        var injector = Injector.create();
        this.injector = injector;
        churn = new Churn(injector.getInstance(Engine.class).world(), entities);
    }

    /// Closes the injector.
    @TearDown
    public void tearDown() {
        if (injector != null) {
            injector.close();
            injector = null;
        }
    }

    /// Destroys an entity, creates one and adds two components and a tag to it through the world.
    @Benchmark
    public void generic() {
        churn().generic();
    }

    /// Destroys an entity, creates one and adds two components and a tag to it through the world's stores.
    @Benchmark
    public void typed() {
        churn().typed();
    }

    private Churn churn() {
        if (churn == null) {
            throw new IllegalStateException("The benchmark is not set up");
        }
        return churn;
    }
}
