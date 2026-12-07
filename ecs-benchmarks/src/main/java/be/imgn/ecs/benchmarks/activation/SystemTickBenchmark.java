package be.imgn.ecs.benchmarks.activation;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.Movers;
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

/// A system's own tick (milestone 5, `SystemTickBenchmark`): `handle.tick(delta)` of W1's `move` in each shape,
/// standalone or in a group (`standalone`), against the same hand-written loop of that shape and the idiomatic loop.
/// Gates: `accessor` / `accessorBaseline` and `field` / `fieldBaseline` ≥ 0.95 at every size.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class SystemTickBenchmark {

    @Param({"10000", "100000", "1000000"})
    private int entities;

    @Param({"true", "false"})
    private boolean standalone;

    private @Nullable Injector injector;
    private SystemGroup accessor = Harness.NO_GROUP;
    private SystemGroup field = Harness.NO_GROUP;
    private @Nullable Baselines baselines;

    /// Creates the benchmark; called by JMH.
    public SystemTickBenchmark() {}

    /// Builds the engine and the entities of both shapes, and looks the handles up.
    @Setup
    public void setUp() {
        setUp(entities, standalone);
    }

    void setUp(int entities, boolean standalone) {
        var injector = Injector.create();
        this.injector = injector;
        var engine = injector.getInstance(Engine.class);
        var movers = new Movers(engine.world());
        for (var i = 0; i < entities; i++) {
            movers.accessor(i);
            movers.field(i);
        }
        var method = standalone ? "standalone" : "grouped";
        accessor = Harness.group(engine.system(TickAccessorHost.class, method)::tick);
        field = Harness.group(engine.system(TickFieldHost.class, method)::tick);
        baselines = injector.getInstance(Baselines.class);
    }

    /// Closes the injector.
    @TearDown
    public void tearDown() {
        if (injector != null) {
            injector.close();
            injector = null;
        }
    }

    private Baselines baselines() {
        if (baselines == null) {
            throw new IllegalStateException("The benchmark is not set up");
        }
        return baselines;
    }

    /// The accessor-shape system's own tick.
    @Benchmark
    public void accessor() {
        accessor.tick(DELTA);
    }

    /// One run of the hand-written accessor-shape loop.
    @Benchmark
    public void accessorBaseline() {
        baselines().single(0).run(DELTA);
    }

    /// The field-shape system's own tick.
    @Benchmark
    public void field() {
        field.tick(DELTA);
    }

    /// One run of the hand-written field-shape loop.
    @Benchmark
    public void fieldBaseline() {
        baselines().single(1).run(DELTA);
    }

    /// One run of the idiomatic loop.
    @Benchmark
    public void idiomaticBaseline() {
        baselines().single(2).run(DELTA);
    }
}
