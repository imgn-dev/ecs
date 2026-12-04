package be.imgn.ecs.benchmarks.commands;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.components.Enemy;
import be.imgn.ecs.benchmarks.components.Health;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.Velocity;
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

/// Entity churn through `Commands` (milestone 2, `CommandsBenchmark`), mixed-shape: W1's `move` over the accessor
/// `Position` and `Velocity`, `decay` over the field `Health`, and `respawn`, which destroys the entities out of
/// hit points and recreates each with `Position`, `Velocity`, `Health` and the `Enemy` tag through its buffer and
/// stores. Hit points are spread over the workload's range and reset to its top, so 1 % or 10 % of the entities
/// respawn per tick. `shapeBaseline` runs the same loops over hand-written storage of the engine's layout and
/// applies the same changes as the engine's flush: each respawned entity created straight in the table its adds end
/// in, found through the same cached transitions when its run differs from the last one looked up in the flush and
/// reused from it otherwise, as the flush's memo does, then its values copied there; `idiomaticBaseline` creates
/// each respawned entity straight in its one table, with no transition. Gate: `library` / `shapeBaseline` ≥ 0.45 at
/// 1 %, ≥ 0.35 at 10 %.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class CommandsBenchmark {

    @Param({"ONE_PERCENT", "TEN_PERCENT"})
    private Workload workload = Workload.ONE_PERCENT;

    @Param({"100000"})
    private int entities;

    private @Nullable Injector injector;
    private @Nullable World world;
    private SystemGroup library = Harness.NO_GROUP;
    private @Nullable ShapeBaseline shapeBaseline;
    private @Nullable IdiomaticBaseline idiomaticBaseline;

    /// Creates the benchmark; called by JMH.
    public CommandsBenchmark() {}

    /// The hit points entity `index` starts with: spread over 1 to `top`, so as many entities run out per tick.
    static int points(int index, int top) {
        return 1 + index % top;
    }

    /// Builds the engine and the library's entities, then the baselines' storage with the same entities.
    @Setup
    public void setUp() {
        setUp(workload, entities);
    }

    void setUp(Workload workload, int entities) {
        var injector = Injector.create();
        this.injector = injector;
        var engine = injector.getInstance(Engine.class);
        var world = engine.world();
        this.world = world;
        var host = injector.getInstance(CommandsHost.class);
        host.top(workload.top());
        var position = world.newValue(Position.class);
        var velocity = world.newValue(Velocity.class);
        var health = world.newValue(Health.class);
        velocity.dx(1);
        velocity.dy(CommandsHost.SLOW);
        for (var i = 0; i < entities; i++) {
            position.x(i);
            position.y(-i);
            health.points = points(i, workload.top());
            var entity = world.create();
            world.add(entity, position);
            world.add(entity, velocity);
            world.add(entity, health);
            world.add(entity, Enemy.class);
        }
        library = engine.systems(CommandsLibrary.class);
        shapeBaseline = new ShapeBaseline(host, workload.top(), entities);
        idiomaticBaseline = new IdiomaticBaseline(workload.top(), entities);
    }

    World world() {
        return requireSetUp(world);
    }

    ShapeBaseline shape() {
        return requireSetUp(shapeBaseline);
    }

    IdiomaticBaseline idiomatic() {
        return requireSetUp(idiomaticBaseline);
    }

    /// Closes the injector.
    @TearDown
    public void tearDown() {
        if (injector != null) {
            injector.close();
            injector = null;
        }
    }

    /// One tick of the three generated systems, the buffer applied at its end.
    @Benchmark
    public void library() {
        library.tick(DELTA);
    }

    /// One run of the hand-written loops of the same shapes, then of the hand-written buffer.
    @Benchmark
    public void shapeBaseline() {
        shape().run(DELTA);
    }

    /// One run of the idiomatic loops, then of the respawns straight in the entities' table.
    @Benchmark
    public void idiomaticBaseline() {
        idiomatic().run(DELTA);
    }

    private static <T> T requireSetUp(@Nullable T state) {
        if (state == null) {
            throw new IllegalStateException("The benchmark is not set up");
        }
        return state;
    }
}
