package be.imgn.ecs.benchmarks.phased;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.Update;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.components.One;
import be.imgn.ecs.benchmarks.components.OneFields;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.Target;
import be.imgn.ecs.benchmarks.components.TargetFields;
import be.imgn.ecs.benchmarks.components.Velocity;
import be.imgn.ecs.benchmarks.components.VelocityFields;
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

/// A phased group (milestone 4, `PhasedGroupBenchmark`): one tick of the shipped `Update` group, whose `@PreUpdate`,
/// `@Update` and `@PostUpdate` phases each hold 8 per-entity systems of two to four small components, alternating
/// between the two shapes, over 100k entities; with 4 no-entity systems, 16 ordering constraints and one `@Flush`
/// with an empty buffer. Mixed-shape: `shapeBaseline` runs the same loops, hand-written over each system's shape,
/// in the same order; `idiomaticBaseline` indexes the columns directly. Gate: `library` / `shapeBaseline` ≥ 0.95.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class PhasedGroupBenchmark {

    private static final int STILL_EVERY = 4;
    private static final float SLOW = 0.5f;

    @Param({"100000"})
    private int entities;

    private @Nullable Injector injector;
    private SystemGroup library = Harness.NO_GROUP;
    private GeneratedSystem[] loops = {};
    private GeneratedSystem idiomaticBaseline = Harness.NO_SYSTEM;
    private Ticks ticks = new Ticks();

    /// Creates the benchmark; called by JMH.
    public PhasedGroupBenchmark() {}

    /// Builds the engine, then the entities, all in one table holding both shapes' four components.
    @Setup
    public void setUp() {
        setUp(entities);
    }

    void setUp(int entities) {
        var injector = Injector.create();
        this.injector = injector;
        var engine = injector.getInstance(Engine.class);
        populate(engine.world(), entities);
        library = engine.systems(Update.class);
        var baselines = injector.getInstance(Baselines.class);
        loops = baselines.loops();
        idiomaticBaseline = baselines.idiomatic();
        ticks = injector.getInstance(Ticks.class);
    }

    // Entity i starts at (i, -i) and moves by (1, 0.5) per second, except one in four, which stands still.
    private static void populate(World world, int entities) {
        var position = world.newValue(Position.class);
        var velocity = world.newValue(Velocity.class);
        var one = world.newValue(One.class);
        var target = world.newValue(Target.class);
        var positionFields = world.newValue(PositionFields.class);
        var velocityFields = world.newValue(VelocityFields.class);
        var oneFields = world.newValue(OneFields.class);
        var targetFields = world.newValue(TargetFields.class);
        for (var i = 0; i < entities; i++) {
            var moving = i % STILL_EVERY != 0;
            position.x(i);
            position.y(-i);
            velocity.dx(moving ? 1 : 0);
            velocity.dy(moving ? SLOW : 0);
            positionFields.x = i;
            positionFields.y = -i;
            velocityFields.dx = moving ? 1 : 0;
            velocityFields.dy = moving ? SLOW : 0;
            var entity = world.create();
            world.add(entity, position);
            world.add(entity, velocity);
            world.add(entity, one);
            world.add(entity, target);
            world.add(entity, positionFields);
            world.add(entity, velocityFields);
            world.add(entity, oneFields);
            world.add(entity, targetFields);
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

    /// Returns the `Update` group; for the equivalence test.
    SystemGroup group() {
        return library;
    }

    /// Returns the sum of the counters of the no-entity systems; for the equivalence test.
    long ticks() {
        return ticks.total();
    }

    /// One tick of the `Update` group: its three phases.
    @Benchmark
    public void library() {
        library.tick(DELTA);
    }

    /// One run of each of the hand-written loops and steps, through `GeneratedSystem.run`, in the group's order.
    @Benchmark
    public void shapeBaseline() {
        for (var loop : loops) {
            loop.run(DELTA);
        }
    }

    /// One run of the idiomatic loops, without dispatch.
    @Benchmark
    public void idiomaticBaseline() {
        idiomaticBaseline.run(DELTA);
    }
}
