package be.imgn.ecs.benchmarks.values;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.Visible;
import be.imgn.ecs.benchmarks.components.VisibleFields;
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

/// A provided object (milestone 6, `ObjectValueBenchmark`): one tick of a group holding a `Camera` provider and the
/// vision's `Culling` consumer over 100k entities in each shape, the consumer's value non-`@Nullable` (checked once
/// per run) or `@Nullable` (`nullable`). Baselines as `ProvidedValueBenchmark`'s, with an object holder; the
/// host-field variants read the camera from a field of the shared holder. Gates: `accessor` / `accessorBaseline` and
/// `field` / `fieldBaseline` ≥ 0.95; the ratios to the host-field variants are reported.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class ObjectValueBenchmark {

    // The span of the abscissae, twice the camera's range.
    private static final int SPAN = 100;

    @Param({"100000"})
    private int entities;

    @Param({"false", "true"})
    private boolean nullable;

    private @Nullable Injector injector;
    private SystemGroup accessor = Harness.NO_GROUP;
    private SystemGroup field = Harness.NO_GROUP;
    private SystemGroup accessorHostField = Harness.NO_GROUP;
    private SystemGroup fieldHostField = Harness.NO_GROUP;
    private @Nullable Baselines baselines;

    /// Creates the benchmark; called by JMH.
    public ObjectValueBenchmark() {}

    /// Builds the engine and the entities of both shapes.
    @Setup
    public void setUp() {
        setUp(entities, nullable);
    }

    void setUp(int entities, boolean nullable) {
        this.nullable = nullable;
        var injector = Injector.create();
        this.injector = injector;
        var engine = injector.getInstance(Engine.class);
        entities(engine.world(), entities);
        accessor = engine.systems(nullable ? Groups.NullableCameraAccessor.class : Groups.CameraAccessor.class);
        field = engine.systems(nullable ? Groups.NullableCameraField.class : Groups.CameraField.class);
        accessorHostField = engine.systems(Groups.CameraHostAccessor.class);
        fieldHostField = engine.systems(Groups.CameraHostField.class);
        baselines = injector.getInstance(Baselines.class);
    }

    // Entity i at (i % 100, -i), not yet culled, in each shape: half of them in the camera's view.
    private static void entities(World world, int entities) {
        var position = world.newValue(Position.class);
        var visible = world.newValue(Visible.class);
        var positionFields = world.newValue(PositionFields.class);
        var visibleFields = world.newValue(VisibleFields.class);
        for (var i = 0; i < entities; i++) {
            position.x(i % SPAN);
            position.y(-i);
            var entity = world.create();
            world.add(entity, position);
            world.add(entity, visible);
            positionFields.x = i % SPAN;
            positionFields.y = -i;
            var fields = world.create();
            world.add(fields, positionFields);
            world.add(fields, visibleFields);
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

    private Baselines baselines() {
        if (baselines == null) {
            throw new IllegalStateException("The benchmark is not set up");
        }
        return baselines;
    }

    /// One tick of the accessor-shape provider and consumer.
    @Benchmark
    public void accessor() {
        accessor.tick(DELTA);
    }

    /// The provider call, then one run of the hand-written accessor-shape loop.
    @Benchmark
    public void accessorBaseline() {
        baselines().camera(nullable, 0).run(DELTA);
    }

    /// One tick of the accessor-shape consumer reading the shared holder.
    @Benchmark
    public void accessorHostField() {
        accessorHostField.tick(DELTA);
    }

    /// One tick of the field-shape provider and consumer.
    @Benchmark
    public void field() {
        field.tick(DELTA);
    }

    /// The provider call, then one run of the hand-written field-shape loop.
    @Benchmark
    public void fieldBaseline() {
        baselines().camera(nullable, 1).run(DELTA);
    }

    /// One tick of the field-shape consumer reading the shared holder.
    @Benchmark
    public void fieldHostField() {
        fieldHostField.tick(DELTA);
    }

    /// The provider call, then one run of the idiomatic loop.
    @Benchmark
    public void idiomaticBaseline() {
        baselines().camera(nullable, 2).run(DELTA);
    }
}
