package be.imgn.ecs.benchmarks.values;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.Previous;
import be.imgn.ecs.benchmarks.components.PreviousFields;
import be.imgn.ecs.benchmarks.components.Sprite;
import be.imgn.ecs.benchmarks.components.SpriteFields;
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

/// A provided float (milestone 6, `ProvidedValueBenchmark`): one tick of a group holding the vision's
/// `Interpolation` provider and `Sprites` consumer, each shape's consumer over its own entities, which the value's
/// edge orders after the provider. The baselines run the provider computation, store its result into a final holder,
/// then the hand-written loop of that shape (or the idiomatic loop) reading it once. `accessorHostField` and
/// `fieldHostField` tick the same consumers reading a field of a shared injected holder a provider stores a constant
/// into. Gates: `accessor` / `accessorBaseline` and `field` / `fieldBaseline` ≥ 0.90 / 0.95 / 0.95 at 10k / 100k
/// / 1M; the ratios to the host-field variants are reported.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class ProvidedValueBenchmark {

    // How far behind its position each sprite was at the previous update, on each axis.
    private static final float LAG = 0.5f;

    @Param({"10000", "100000", "1000000"})
    private int entities;

    private @Nullable Injector injector;
    private SystemGroup accessor = Harness.NO_GROUP;
    private SystemGroup field = Harness.NO_GROUP;
    private SystemGroup accessorHostField = Harness.NO_GROUP;
    private SystemGroup fieldHostField = Harness.NO_GROUP;
    private @Nullable Baselines baselines;

    /// Creates the benchmark; called by JMH.
    public ProvidedValueBenchmark() {}

    /// Builds the engine and the sprites of both shapes.
    @Setup
    public void setUp() {
        setUp(entities);
    }

    void setUp(int entities) {
        var injector = Injector.create();
        this.injector = injector;
        var engine = injector.getInstance(Engine.class);
        sprites(engine.world(), entities);
        accessor = engine.systems(Groups.AlphaAccessor.class);
        field = engine.systems(Groups.AlphaField.class);
        accessorHostField = engine.systems(Groups.AlphaHostAccessor.class);
        fieldHostField = engine.systems(Groups.AlphaHostField.class);
        baselines = injector.getInstance(Baselines.class);
    }

    // Sprite i at (i, -i), previously half a unit behind on each axis, in each shape.
    private static void sprites(World world, int entities) {
        var position = world.newValue(Position.class);
        var previous = world.newValue(Previous.class);
        var sprite = world.newValue(Sprite.class);
        var positionFields = world.newValue(PositionFields.class);
        var previousFields = world.newValue(PreviousFields.class);
        var spriteFields = world.newValue(SpriteFields.class);
        for (var i = 0; i < entities; i++) {
            position.x(i);
            position.y(-i);
            previous.x(i - LAG);
            previous.y(-i + LAG);
            var entity = world.create();
            world.add(entity, position);
            world.add(entity, previous);
            world.add(entity, sprite);
            positionFields.x = i;
            positionFields.y = -i;
            previousFields.x = i - LAG;
            previousFields.y = -i + LAG;
            var fields = world.create();
            world.add(fields, positionFields);
            world.add(fields, previousFields);
            world.add(fields, spriteFields);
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

    /// The provider computation, then one run of the hand-written accessor-shape loop.
    @Benchmark
    public void accessorBaseline() {
        baselines().alpha(0).run(DELTA);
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

    /// The provider computation, then one run of the hand-written field-shape loop.
    @Benchmark
    public void fieldBaseline() {
        baselines().alpha(1).run(DELTA);
    }

    /// One tick of the field-shape consumer reading the shared holder.
    @Benchmark
    public void fieldHostField() {
        fieldHostField.tick(DELTA);
    }

    /// The provider computation, then one run of the idiomatic loop.
    @Benchmark
    public void idiomaticBaseline() {
        baselines().alpha(2).run(DELTA);
    }
}
