package be.imgn.ecs.benchmarks.querylookup;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.components.Marker0;
import be.imgn.ecs.benchmarks.components.Marker1;
import be.imgn.ecs.benchmarks.components.Marker2;
import be.imgn.ecs.benchmarks.components.Marker3;
import be.imgn.ecs.benchmarks.components.Marker4;
import be.imgn.ecs.benchmarks.components.Marker5;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.inject.Injector;
import java.util.SplittableRandom;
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

/// Query lookups (milestone 3, `QueryLookupBenchmark`), accessor shape only, since the operations read no component:
/// the entities spread evenly over the 64 tables of six markers, a query matching the 32 holding the last one.
/// `COUNT` sums the matching tables' sizes; `CONTAINS` tests random live handles. In the `PARAMETER` setting a
/// per-entity system calls its `Query` parameter once per entity, `accessorBaseline` the same host method over a
/// hand-written query laid out as the engine's (matching tables, entity records, a flag per table id); in the `WORLD`
/// setting a loop between ticks calls a query from `World.query` once per entity, `accessorBaseline` the same loop
/// over the hand-written query. `idiomaticBaseline` runs the operation once per entity from a loop indexing the
/// hand-written query's arrays directly. Gate: `accessor` / `accessorBaseline` ≥ 0.90 in each combination.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class QueryLookupBenchmark {

    /// Tables: one per subset of the six markers.
    private static final int TABLES = 1 << 6;

    // Fixed, so every fork tests the same handles.
    private static final long SEED = 42;

    @Param({"COUNT", "CONTAINS"})
    private Operation operation = Operation.COUNT;

    @Param({"PARAMETER", "WORLD"})
    private Setting setting = Setting.PARAMETER;

    @Param({"100000"})
    private int entities;

    private @Nullable Injector injector;
    private @Nullable WorldLoops loops;
    private SystemGroup accessor = Harness.NO_GROUP;
    private SystemGroup accessorBaseline = Harness.NO_GROUP;
    private SystemGroup idiomaticBaseline = Harness.NO_GROUP;

    /// Creates the benchmark; called by JMH.
    public QueryLookupBenchmark() {}

    /// Builds the engine, the entities over 64 tables, the random handles, the world's query and the hand-written
    /// one.
    @Setup
    public void setUp() {
        setUp(operation, setting, entities);
    }

    void setUp(Operation operation, Setting setting, int entities) {
        var injector = Injector.create();
        this.injector = injector;
        var engine = injector.getInstance(Engine.class);
        var world = engine.world();
        var position = world.newValue(Position.class);
        Object[] markers = {
            world.newValue(Marker0.class),
            world.newValue(Marker1.class),
            world.newValue(Marker2.class),
            world.newValue(Marker3.class),
            world.newValue(Marker4.class),
            world.newValue(Marker5.class)
        };
        var handles = new long[entities];
        for (var i = 0; i < entities; i++) {
            position.x(i);
            position.y(-i);
            var entity = world.create();
            world.add(entity, position);
            mark(world, entity, i % TABLES, markers);
            handles[i] = entity;
        }
        shuffle(handles);
        var host = injector.getInstance(LookupHost.class);
        host.handles(handles);
        var baselines = injector.getInstance(Baselines.class);
        var all = baselines.all();
        var lookup = new Lookup(all.tables(), all.count(), baselines.components());
        var loops = new WorldLoops(world.query(Aspect.with(Position.class, Marker5.class)), lookup, handles);
        this.loops = loops;
        baselines.idiomatic().set(lookup, operation, handles);
        var idiomatic = baselines.idiomatic();
        idiomaticBaseline = Harness.group(idiomatic::run);
        var count = operation == Operation.COUNT;
        if (setting == Setting.PARAMETER) {
            accessor = engine.systems(count ? LookupCount.class : LookupContains.class);
            baselines.count().matching(lookup);
            baselines.contains().matching(lookup);
            accessorBaseline = Harness.group(count ? baselines.count()::run : baselines.contains()::run);
        } else {
            accessor = Harness.group(count ? delta -> loops.count() : delta -> loops.contains());
            accessorBaseline =
                    Harness.group(count ? delta -> loops.countBaseline() : delta -> loops.containsBaseline());
        }
    }

    /// Adds the markers whose bits are set in `subset`, in marker order.
    private static void mark(World world, long entity, int subset, Object[] markers) {
        for (var marker = 0; marker < markers.length; marker++) {
            if ((subset >>> marker & 1) != 0) {
                world.add(entity, markers[marker]);
            }
        }
    }

    private static void shuffle(long[] handles) {
        var random = new SplittableRandom(SEED);
        for (var i = handles.length - 1; i > 0; i--) {
            var j = random.nextInt(i + 1);
            var handle = handles[i];
            handles[i] = handles[j];
            handles[j] = handle;
        }
    }

    /// Returns what the operation accumulated, whichever method ran: the host's total, the world loops' and the
    /// idiomatic loop's, summed.
    long total() {
        var injector = this.injector;
        var loops = this.loops;
        if (injector == null || loops == null) {
            throw new IllegalStateException("The benchmark is not set up");
        }
        return injector.getInstance(LookupHost.class).total()
                + loops.total()
                + injector.getInstance(Baselines.class).idiomatic().total();
    }

    /// Closes the injector.
    @TearDown
    public void tearDown() {
        if (injector != null) {
            injector.close();
            injector = null;
        }
    }

    /// The operation once per entity, from the library: the system's `Query` parameter or the world's query.
    @Benchmark
    public void accessor() {
        accessor.tick(DELTA);
    }

    /// The operation once per entity, over the hand-written query, from the same loop.
    @Benchmark
    public void accessorBaseline() {
        accessorBaseline.tick(DELTA);
    }

    /// The operation once per entity, indexing the hand-written query's arrays directly.
    @Benchmark
    public void idiomaticBaseline() {
        idiomaticBaseline.tick(DELTA);
    }
}
