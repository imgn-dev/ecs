package be.imgn.ecs.benchmarks.storeaccess;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.Target;
import be.imgn.ecs.benchmarks.components.TargetFields;
import be.imgn.ecs.spi.GeneratedSystem;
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

/// Random access through stores (milestone 2, `StoreAccessBenchmark`): over one table per shape, `follow` reads a
/// random other entity's position through `@Read Store` and moves its own position towards it, so the store copy of
/// both shapes is measured. The shape baselines repeat the generated store's `read` by hand (handle decoding,
/// generation check and record lookup, column lookup, copy through the value's members); the idiomatic loop indexes
/// the target's row directly. Gates: `accessor` / `accessorBaseline` and `field` / `fieldBaseline` ≥ 0.90.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class StoreAccessBenchmark {

    // Fixed, so every fork and both shapes follow the same targets.
    private static final long SEED = 42;

    @Param({"100000", "1000000"})
    private int entities;

    private @Nullable Injector injector;
    private SystemGroup accessor = Harness.NO_GROUP;
    private SystemGroup field = Harness.NO_GROUP;
    private GeneratedSystem accessorBaseline = Harness.NO_SYSTEM;
    private GeneratedSystem fieldBaseline = Harness.NO_SYSTEM;
    private GeneratedSystem idiomaticBaseline = Harness.NO_SYSTEM;

    /// Creates the benchmark; called by JMH.
    public StoreAccessBenchmark() {}

    /// Builds the engine, then the entities of both shapes, each shape in its own table and each entity targeting a
    /// random other entity of its shape.
    @Setup
    public void setUp() {
        setUp(entities);
    }

    void setUp(int entities) {
        var injector = Injector.create();
        this.injector = injector;
        var engine = injector.getInstance(Engine.class);
        var world = engine.world();
        var position = world.newValue(Position.class);
        var accessors = new long[entities];
        for (var i = 0; i < entities; i++) {
            position.x(i);
            position.y(-i);
            accessors[i] = world.create();
            world.add(accessors[i], position);
        }
        var positionFields = world.newValue(PositionFields.class);
        var fields = new long[entities];
        for (var i = 0; i < entities; i++) {
            positionFields.x = i;
            positionFields.y = -i;
            fields[i] = world.create();
            world.add(fields[i], positionFields);
        }
        var target = world.newValue(Target.class);
        var targetFields = world.newValue(TargetFields.class);
        var random = new SplittableRandom(SEED);
        for (var i = 0; i < entities; i++) {
            var other = other(random, i, entities);
            target.entity(accessors[other]);
            world.add(accessors[i], target);
            targetFields.entity = fields[other];
            world.add(fields[i], targetFields);
        }
        accessor = engine.systems(StoreAccessAccessor.class);
        field = engine.systems(StoreAccessField.class);
        var baselines = injector.getInstance(Baselines.class);
        baselines.index();
        accessorBaseline = baselines.accessor();
        fieldBaseline = baselines.field();
        idiomaticBaseline = baselines.idiomatic();
    }

    // A random index other than i.
    private static int other(SplittableRandom random, int i, int entities) {
        var other = random.nextInt(entities - 1);
        return other < i ? other : other + 1;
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

    /// One run of the hand-written accessor-shape loop and store.
    @Benchmark
    public void accessorBaseline() {
        accessorBaseline.run(DELTA);
    }

    /// One tick of the generated field-shape system.
    @Benchmark
    public void field() {
        field.tick(DELTA);
    }

    /// One run of the hand-written field-shape loop and store.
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
