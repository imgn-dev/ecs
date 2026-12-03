package be.imgn.ecs.benchmarks.iteration;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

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

/// W1's `move` over one table per shape (milestone 1, `IterationBenchmark`): one tick of the generated system of
/// each shape, of the hand-written loop of the same shape, and of the idiomatic loop. Gates: `accessor` /
/// `accessorBaseline` and `field` / `fieldBaseline` ≥ 0.90 at 10k entities, ≥ 0.95 at 100k and 1M.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class IterationBenchmark {

    @Param({"10000", "100000", "1000000"})
    private int entities;

    private @Nullable Injector injector;
    private SystemGroup accessor = Harness.NO_GROUP;
    private SystemGroup field = Harness.NO_GROUP;
    private GeneratedSystem accessorBaseline = Harness.NO_SYSTEM;
    private GeneratedSystem fieldBaseline = Harness.NO_SYSTEM;
    private GeneratedSystem idiomaticBaseline = Harness.NO_SYSTEM;

    /// Creates the benchmark; called by JMH.
    public IterationBenchmark() {}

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
        accessor = engine.systems(IterationAccessor.class);
        field = engine.systems(IterationField.class);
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
        accessor.tick(DELTA);
    }

    /// One run of the hand-written accessor-shape loop.
    @Benchmark
    public void accessorBaseline() {
        accessorBaseline.run(DELTA);
    }

    /// One tick of the generated field-shape system.
    @Benchmark
    public void field() {
        field.tick(DELTA);
    }

    /// One run of the hand-written field-shape loop.
    @Benchmark
    public void fieldBaseline() {
        fieldBaseline.run(DELTA);
    }

    /// One run of the idiomatic loop over the accessor shape's columns.
    @Benchmark
    public void idiomaticBaseline() {
        idiomaticBaseline.run(DELTA);
    }
}
