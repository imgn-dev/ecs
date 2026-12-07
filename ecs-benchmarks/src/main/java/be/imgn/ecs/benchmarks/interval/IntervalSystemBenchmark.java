package be.imgn.ecs.benchmarks.interval;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.Movers;
import be.imgn.ecs.spi.GeneratedSystem;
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

/// An interval system (milestone 4, `IntervalSystemBenchmark`): W1's `move` with `@Interval(0.5f)` over one table per
/// shape, ticked by half the interval, so it runs on every second tick: one tick of the generated system of each
/// shape, of the same accumulator around the hand-written loop of that shape, and around the idiomatic loop. Gates:
/// `accessor` / `accessorBaseline` and `field` / `fieldBaseline` ≥ 0.95 at every size.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class IntervalSystemBenchmark {

    /// The interval of the systems and of the baselines.
    static final float INTERVAL = 0.5f;

    /// The delta of every tick: half the interval.
    static final float TICK = 0.25f;

    @Param({"10000", "100000", "1000000"})
    private int entities;

    private @Nullable Injector injector;
    private SystemGroup accessor = Harness.NO_GROUP;
    private SystemGroup field = Harness.NO_GROUP;
    private GeneratedSystem accessorBaseline = Harness.NO_SYSTEM;
    private GeneratedSystem fieldBaseline = Harness.NO_SYSTEM;
    private GeneratedSystem idiomaticBaseline = Harness.NO_SYSTEM;

    /// Creates the benchmark; called by JMH.
    public IntervalSystemBenchmark() {}

    /// Builds the engine, then the entities of both shapes, each shape in its own table.
    @Setup
    public void setUp() {
        setUp(entities);
    }

    void setUp(int entities) {
        var injector = Injector.create();
        this.injector = injector;
        var engine = injector.getInstance(Engine.class);
        var movers = new Movers(engine.world());
        for (var i = 0; i < entities; i++) {
            movers.accessor(i);
            movers.field(i);
        }
        accessor = engine.systems(IntervalAccessor.class);
        field = engine.systems(IntervalField.class);
        var baselines = injector.getInstance(Baselines.class);
        accessorBaseline = baselines.accessor();
        fieldBaseline = baselines.field();
        idiomaticBaseline = baselines.idiomatic();
    }

    /// Closes the injector.
    @TearDown
    public void tearDown() {
        if (injector != null) {
            injector.close();
            injector = null;
        }
    }

    /// One tick of the generated accessor-shape system.
    @Benchmark
    public void accessor() {
        accessor.tick(TICK);
    }

    /// One run of the hand-written accessor-shape loop.
    @Benchmark
    public void accessorBaseline() {
        accessorBaseline.run(TICK);
    }

    /// One tick of the generated field-shape system.
    @Benchmark
    public void field() {
        field.tick(TICK);
    }

    /// One run of the hand-written field-shape loop.
    @Benchmark
    public void fieldBaseline() {
        fieldBaseline.run(TICK);
    }

    /// One run of the idiomatic loop over the accessor shape's columns.
    @Benchmark
    public void idiomaticBaseline() {
        idiomaticBaseline.run(TICK);
    }
}
