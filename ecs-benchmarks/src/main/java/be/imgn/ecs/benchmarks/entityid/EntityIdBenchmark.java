package be.imgn.ecs.benchmarks.entityid;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.components.Target;
import be.imgn.ecs.benchmarks.components.TargetFields;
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

/// `forget(Target, @EntityId long, World)` over one table per shape (milestone 1, `EntityIdBenchmark`), each entity
/// targeting the next one, except one in four, whose target is dead. The baselines read the same entities column
/// and call `isAlive` through the same `World` instance. One tick of the generated system of each shape, of the
/// hand-written loop of the same shape, and of the idiomatic loop. Gates: `accessor` / `accessorBaseline` and
/// `field` / `fieldBaseline` ≥ 0.95.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class EntityIdBenchmark {

    /// One entity in this many targets a dead one.
    private static final int DEAD_EVERY = 4;

    @Param({"100000", "1000000"})
    private int entities;

    private @Nullable Injector injector;
    private SystemGroup accessor = Harness.NO_GROUP;
    private SystemGroup field = Harness.NO_GROUP;
    private GeneratedSystem accessorBaseline = Harness.NO_SYSTEM;
    private GeneratedSystem fieldBaseline = Harness.NO_SYSTEM;
    private GeneratedSystem idiomaticBaseline = Harness.NO_SYSTEM;

    /// Creates the benchmark; called by JMH.
    public EntityIdBenchmark() {}

    /// Builds the engine, then the entities of both shapes, each shape in its own table, and the dead targets.
    @Setup
    public void setUp() {
        setUp(entities);
    }

    void setUp(int entities) {
        var injector = Injector.create();
        this.injector = injector;
        var engine = injector.getInstance(Engine.class);
        var world = engine.world();
        var dead = dead(world, (entities + DEAD_EVERY - 1) / DEAD_EVERY);
        var target = world.newValue(Target.class);
        var targets = entities(world, entities);
        for (var i = 0; i < entities; i++) {
            target.entity(target(targets, dead, i));
            world.add(targets[i], target);
        }
        var targetFields = world.newValue(TargetFields.class);
        targets = entities(world, entities);
        for (var i = 0; i < entities; i++) {
            targetFields.entity = target(targets, dead, i);
            world.add(targets[i], targetFields);
        }
        accessor = engine.systems(EntityIdAccessor.class);
        field = engine.systems(EntityIdField.class);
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

    /// Returns the handles of entities created and destroyed: their indices are recycled, their handles stay dead.
    private static long[] dead(World world, int count) {
        var dead = entities(world, count);
        for (var entity : dead) {
            world.destroy(entity);
        }
        return dead;
    }

    private static long[] entities(World world, int count) {
        var entities = new long[count];
        for (var i = 0; i < count; i++) {
            entities[i] = world.create();
        }
        return entities;
    }

    /// The target of entity `i`: the next entity, or a dead one for one in [#DEAD_EVERY].
    private static long target(long[] entities, long[] dead, int i) {
        return i % DEAD_EVERY == 0 ? dead[i / DEAD_EVERY] : entities[(i + 1) % entities.length];
    }
}
