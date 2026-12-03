package be.imgn.ecs.benchmarks.fieldkinds;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.components.Kind;
import be.imgn.ecs.benchmarks.components.Mixed;
import be.imgn.ecs.benchmarks.components.MixedFields;
import be.imgn.ecs.benchmarks.components.One;
import be.imgn.ecs.benchmarks.components.OneFields;
import be.imgn.ecs.benchmarks.components.Wide;
import be.imgn.ecs.benchmarks.components.WideFields;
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

/// Member kinds (milestone 1, `FieldKindsBenchmark`): `MIXED`, one member of each primitive type, an enum and a
/// `String`, the numbers updated and the references unchanged; `WIDE`, one member of a sixteen-member component
/// read (the spike's W2). One tick of the generated system of each shape, of the hand-written loop of the same
/// shape, and of the idiomatic loop, over one table per shape. Gates: `accessor` / `accessorBaseline` and `field` /
/// `fieldBaseline` ≥ 0.95.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class FieldKindsBenchmark {

    private static final String NAME = "mixed";

    @Param({"MIXED", "WIDE"})
    private Workload workload = Workload.MIXED;

    @Param({"100000", "1000000"})
    private int entities;

    private @Nullable Injector injector;
    private SystemGroup accessor = Harness.NO_GROUP;
    private SystemGroup field = Harness.NO_GROUP;
    private GeneratedSystem accessorBaseline = Harness.NO_SYSTEM;
    private GeneratedSystem fieldBaseline = Harness.NO_SYSTEM;
    private GeneratedSystem idiomaticBaseline = Harness.NO_SYSTEM;

    /// Creates the benchmark; called by JMH.
    public FieldKindsBenchmark() {}

    /// Builds the engine, then the workload's entities in both shapes, each shape in its own table.
    @Setup
    public void setUp() {
        setUp(workload, entities);
    }

    void setUp(Workload workload, int entities) {
        var injector = Injector.create();
        this.injector = injector;
        var engine = injector.getInstance(Engine.class);
        var world = engine.world();
        if (workload == Workload.MIXED) {
            mixed(world, entities);
            accessor = engine.systems(MixedAccessor.class);
            field = engine.systems(MixedField.class);
        } else {
            wide(world, entities);
            accessor = engine.systems(WideAccessor.class);
            field = engine.systems(WideField.class);
        }
        var baselines = injector.getInstance(Baselines.class);
        accessorBaseline = baselines.accessor(workload);
        fieldBaseline = baselines.field(workload);
        idiomaticBaseline = baselines.idiomatic(workload);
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

    private static void mixed(World world, int entities) {
        var mixed = world.newValue(Mixed.class);
        var fields = world.newValue(MixedFields.class);
        for (var i = 0; i < entities; i++) {
            var even = i % 2 == 0;
            var kind = even ? Kind.SMALL : Kind.LARGE;
            mixed.active(even);
            mixed.count(i);
            mixed.energy(i);
            mixed.glyph((char) i);
            mixed.kind(kind);
            mixed.level((byte) i);
            mixed.name(NAME);
            mixed.rank((short) i);
            mixed.speed(i);
            mixed.ticks(i);
            world.add(world.create(), mixed);
            fields.active = even;
            fields.count = i;
            fields.energy = i;
            fields.glyph = (char) i;
            fields.kind = kind;
            fields.level = (byte) i;
            fields.name = NAME;
            fields.rank = (short) i;
            fields.speed = i;
            fields.ticks = i;
            world.add(world.create(), fields);
        }
    }

    private static void wide(World world, int entities) {
        var one = world.newValue(One.class);
        var wide = world.newValue(Wide.class);
        var oneFields = world.newValue(OneFields.class);
        var wideFields = world.newValue(WideFields.class);
        for (var i = 0; i < entities; i++) {
            wide.f03(i);
            var entity = world.create();
            world.add(entity, one);
            world.add(entity, wide);
            wideFields.f03 = i;
            entity = world.create();
            world.add(entity, oneFields);
            world.add(entity, wideFields);
        }
    }
}
