package be.imgn.ecs.benchmarks.groupoverhead;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.benchmarks.Harness;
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

/// The cost of unused buffers (milestone 2, `EmptyCommandsBenchmark`): `GroupOverheadBenchmark`'s workload, ticking
/// either the group of its 64 systems (`without`) or a group of the same 64 systems each also taking a `Commands`
/// and a `@Read Store<Position>` it does not use, with one `@Flush` in the middle (`with`), so `with` adds setting
/// and clearing each buffer's recording flag around its system and applying the empty buffers. Accessor shape only:
/// it measures dispatch and the recording flags, not the shape. Gate: `accessor` (`with`) / `accessor` (`without`)
/// ≥ 0.95; `accessor` / `accessorBaseline` is reported for both.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class EmptyCommandsBenchmark {

    static final String WITH = "with";
    static final String WITHOUT = "without";

    @Param({WITH, WITHOUT})
    private String commands = WITH;

    @Param({"100"})
    private int entities;

    private @Nullable Injector injector;
    private SystemGroup accessor = Harness.NO_GROUP;
    private GeneratedSystem[] loops = new GeneratedSystem[0];
    private GeneratedSystem idiomaticBaseline = Harness.NO_SYSTEM;

    /// Creates the benchmark; called by JMH.
    public EmptyCommandsBenchmark() {}

    /// Builds the engine, the entities and the 15 empty tables of `GroupOverheadBenchmark`.
    @Setup
    public void setUp() {
        setUp(commands, entities);
    }

    void setUp(String commands, int entities) {
        if (!commands.equals(WITH) && !commands.equals(WITHOUT)) {
            throw new IllegalArgumentException("commands is with or without, not " + commands);
        }
        var injector = Injector.create();
        this.injector = injector;
        var engine = injector.getInstance(Engine.class);
        GroupOverheadBenchmark.populate(engine.world(), entities);
        var baselines = injector.getInstance(Baselines.class);
        if (commands.equals(WITH)) {
            accessor = engine.systems(EmptyCommandsAccessor.class);
            loops = baselines.emptyCommandsLoops();
        } else {
            accessor = engine.systems(GroupOverheadAccessor.class);
            loops = baselines.loops();
        }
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

    /// One tick of the group of 64 generated systems, with or without their buffers and stores.
    @Benchmark
    public void accessor() {
        accessor.tick(DELTA);
    }

    /// One run of each of the 64 hand-written loops, through `GeneratedSystem.run`.
    @Benchmark
    public void accessorBaseline() {
        for (var loop : loops) {
            loop.run(DELTA);
        }
    }

    /// One run of the idiomatic loop: the 64 updates over the same tables, without dispatch.
    @Benchmark
    public void idiomaticBaseline() {
        idiomaticBaseline.run(DELTA);
    }
}
