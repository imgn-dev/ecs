package be.imgn.ecs.benchmarks.groupoverhead;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.Movers;
import be.imgn.ecs.benchmarks.components.Marker0;
import be.imgn.ecs.benchmarks.components.Marker1;
import be.imgn.ecs.benchmarks.components.Marker2;
import be.imgn.ecs.benchmarks.components.Marker3;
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

/// Dispatch and empty tables (milestone 1, `GroupOverheadBenchmark`): 64 `move` systems (8 hosts × 8) in one group
/// over 100 entities in one table, plus the 15 empty matching tables churn left (every non-empty subset of four
/// marker components). Accessor shape only: it measures dispatch and empty-table skipping, not the shape. The
/// baseline calls 64 hand-written loop classes through `GeneratedSystem.run`, each walking the same 16 tables.
/// Gate: `accessor` / `accessorBaseline` ≥ 0.90.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class GroupOverheadBenchmark {

    @Param({"100"})
    private int entities;

    private @Nullable Injector injector;
    private SystemGroup accessor = Harness.NO_GROUP;
    private GeneratedSystem[] loops = new GeneratedSystem[0];
    private GeneratedSystem idiomaticBaseline = Harness.NO_SYSTEM;

    /// Creates the benchmark; called by JMH.
    public GroupOverheadBenchmark() {}

    /// Builds the engine, the entities, and the 15 empty tables: an entity is created in each, then destroyed.
    @Setup
    public void setUp() {
        setUp(entities);
    }

    void setUp(int entities) {
        var injector = Injector.create();
        this.injector = injector;
        var engine = injector.getInstance(Engine.class);
        populate(engine.world(), entities);
        accessor = engine.systems(GroupOverheadAccessor.class);
        var baselines = injector.getInstance(Baselines.class);
        loops = baselines.loops();
        idiomaticBaseline = baselines.idiomatic();
    }

    /// Creates the entities in one table, and the 15 empty tables: an entity is created in each, then destroyed.
    static void populate(World world, int entities) {
        var movers = new Movers(world);
        for (var i = 0; i < entities; i++) {
            movers.accessor(i);
        }
        Object[] markers = {
            world.newValue(Marker0.class),
            world.newValue(Marker1.class),
            world.newValue(Marker2.class),
            world.newValue(Marker3.class)
        };
        for (var subset = 1; subset < 1 << markers.length; subset++) {
            var entity = movers.accessor(0);
            for (var marker = 0; marker < markers.length; marker++) {
                if ((subset >>> marker & 1) != 0) {
                    world.add(entity, markers[marker]);
                }
            }
            world.destroy(entity);
        }
    }

    /// Closes the injector.
    @TearDown
    public void tearDown() {
        if (injector != null) {
            injector.close();
            injector = null;
        }
    }

    /// One tick of the group of 64 generated systems.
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
