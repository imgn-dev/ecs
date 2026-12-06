package be.imgn.ecs.benchmarks.aspectfilter;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.components.Burning;
import be.imgn.ecs.benchmarks.components.Enemy;
import be.imgn.ecs.benchmarks.components.Frozen;
import be.imgn.ecs.benchmarks.components.Health;
import be.imgn.ecs.benchmarks.components.HealthPoints;
import be.imgn.ecs.benchmarks.components.Marker0;
import be.imgn.ecs.benchmarks.components.Poisoned;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.inject.Injector;
import java.util.List;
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

/// Aspect filtering (milestone 3, `AspectFilterBenchmark`): `hurt` (`@With(Enemy)`, `@Without(Frozen)`,
/// `@WithAny({Burning, Poisoned})`) over the entities of 8 tables per shape, spread evenly, half of the tables
/// matching; each table that does not match fails one clause of the aspect. The shape baselines are matched by the
/// engine against the same aspect, so they loop over the same tables. Gates: `accessor` / `accessorBaseline` and
/// `field` / `fieldBaseline` ≥ 0.90 at 10k, ≥ 0.95 at 100k and 1M.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class AspectFilterBenchmark {

    /// The tags (and the marker) of each table beyond the health component: the last four match `hurt`'s aspect.
    private static final List<List<Class<?>>> TABLES = List.of(
            List.of(),
            List.of(Enemy.class),
            List.of(Enemy.class, Frozen.class, Burning.class),
            List.of(Burning.class, Poisoned.class),
            List.of(Enemy.class, Burning.class),
            List.of(Enemy.class, Poisoned.class),
            List.of(Enemy.class, Burning.class, Poisoned.class),
            List.of(Enemy.class, Burning.class, Marker0.class));

    /// The hit points every entity starts with: more than any run lowers them by.
    private static final int POINTS = 1_000_000_000;

    @Param({"10000", "100000", "1000000"})
    private int entities;

    private @Nullable Injector injector;
    private SystemGroup accessor = Harness.NO_GROUP;
    private SystemGroup field = Harness.NO_GROUP;
    private GeneratedSystem accessorBaseline = Harness.NO_SYSTEM;
    private GeneratedSystem fieldBaseline = Harness.NO_SYSTEM;
    private GeneratedSystem idiomaticBaseline = Harness.NO_SYSTEM;

    /// Creates the benchmark; called by JMH.
    public AspectFilterBenchmark() {}

    /// Builds the engine, then the entities of both shapes, each shape in its own 8 tables.
    @Setup
    public void setUp() {
        setUp(entities);
    }

    void setUp(int entities) {
        var injector = Injector.create();
        this.injector = injector;
        var engine = injector.getInstance(Engine.class);
        var world = engine.world();
        var healthPoints = world.newValue(HealthPoints.class);
        healthPoints.points(POINTS);
        var health = world.newValue(Health.class);
        health.points = POINTS;
        var marker = world.newValue(Marker0.class);
        for (var i = 0; i < entities; i++) {
            var tags = TABLES.get(i % TABLES.size());
            place(world, healthPoints, tags, marker);
            place(world, health, tags, marker);
        }
        accessor = engine.systems(AspectFilterAccessor.class);
        field = engine.systems(AspectFilterField.class);
        var baselines = injector.getInstance(Baselines.class);
        accessorBaseline = baselines.accessor();
        fieldBaseline = baselines.field();
        idiomaticBaseline = baselines.idiomatic();
    }

    // Creates an entity with a health value, then its tags and marker in order.
    private static void place(World world, Object health, List<Class<?>> tags, Marker0 marker) {
        var entity = world.create();
        world.add(entity, health);
        for (var tag : tags) {
            if (tag == Marker0.class) {
                world.add(entity, marker);
            } else {
                world.add(entity, tag);
            }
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

    /// One run of the idiomatic loop over the accessor shape's column.
    @Benchmark
    public void idiomaticBaseline() {
        idiomaticBaseline.run(DELTA);
    }
}
