package be.imgn.ecs.benchmarks.parallel;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.Movers;
import java.util.concurrent.TimeUnit;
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

/// `ParallelScalingBenchmark`'s `parallelLight` (milestone 11): milestone 1's `move` as one `@Parallel` system,
/// memory-bound, in each shape, with `participants` participants, against hand-written loops of the same shape in the
/// engine's chunks across a crew, and the idiomatic parallel loop. Gates at every gated count P, at 1M entities:
/// `r(P) ≥ 0.85` and `S_e(P) ≥ 0.85 × S_b(P)`. Run at 1k, 10k and 100k entities, it is `breakEven`, reported: the
/// smallest count where `S_e(4) > 1`.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class ParallelLightBenchmark extends Participants {

    private static final int STILL_EVERY = 4;
    private static final float SLOW = 0.5f;

    @Param({"1000000"})
    private int entities;

    @Param({"1", "2", "4", "8"})
    private int participants;

    private SystemGroup accessor = Harness.NO_GROUP;
    private SystemGroup field = Harness.NO_GROUP;
    private float delta;
    private float[] x = new float[0];
    private float[] y = new float[0];
    private float[] dx = new float[0];
    private float[] dy = new float[0];
    private float[] fx = new float[0];
    private float[] fy = new float[0];
    private float[] fdx = new float[0];
    private float[] fdy = new float[0];
    private PositionView[] positions = new PositionView[0];
    private VelocityView[] velocities = new VelocityView[0];
    private PositionFieldsView[] positionFields = new PositionFieldsView[0];
    private VelocityFieldsView[] velocityFields = new VelocityFieldsView[0];
    private final Crew.Job accessorJob = this::accessorRows;
    private final Crew.Job fieldJob = this::fieldRows;
    private final Crew.Job idiomaticJob = this::idiomaticRows;

    /// Creates the benchmark; called by JMH.
    public ParallelLightBenchmark() {}

    /// Builds the engine and the crew, the entities of both shapes and the baselines' columns.
    @Setup
    public void setUp() {
        setUp(entities, participants);
    }

    void setUp(int entities, int participants) {
        var rig = new Rig(participants);
        rig(rig);
        var movers = new Movers(rig.engine().world());
        x = new float[entities];
        y = new float[entities];
        dx = new float[entities];
        dy = new float[entities];
        for (var i = 0; i < entities; i++) {
            movers.accessor(i);
            movers.field(i);
            var moving = i % STILL_EVERY != 0;
            x[i] = i;
            y[i] = -i;
            dx[i] = moving ? 1 : 0;
            dy[i] = moving ? SLOW : 0;
        }
        fx = x.clone();
        fy = y.clone();
        fdx = dx.clone();
        fdy = dy.clone();
        accessor = rig.engine().systems(LightAccessor.class);
        field = rig.engine().systems(LightField.class);
        positions = new PositionView[participants];
        velocities = new VelocityView[participants];
        positionFields = new PositionFieldsView[participants];
        velocityFields = new VelocityFieldsView[participants];
        for (var p = 0; p < participants; p++) {
            positions[p] = new PositionView.Padded();
            positions[p].attach(x, y);
            velocities[p] = new VelocityView.Padded();
            velocities[p].attach(dx, dy);
            positionFields[p] = new PositionFieldsView.Padded();
            positionFields[p].attach(fx, fy);
            velocityFields[p] = new VelocityFieldsView.Padded();
            velocityFields[p].attach(fdx, fdy);
        }
    }

    /// Stops the crew and closes the engine.
    @TearDown
    public void tearDown() {
        close();
    }

    /// One tick of the accessor-shape `@Parallel` system.
    @Benchmark
    public void accessor() {
        accessor.tick(DELTA);
    }

    /// The hand-written accessor-shape loop, in the engine's chunks across the crew.
    @Benchmark
    public void accessorBaseline() {
        delta = DELTA;
        rig().crew().rows(accessorJob, x.length);
    }

    /// One tick of the field-shape `@Parallel` system.
    @Benchmark
    public void field() {
        field.tick(DELTA);
    }

    /// The hand-written field-shape loop, in the engine's chunks across the crew.
    @Benchmark
    public void fieldBaseline() {
        delta = DELTA;
        rig().crew().rows(fieldJob, fx.length);
    }

    /// The idiomatic loop over the accessor-shape baseline's columns, in the engine's chunks across the crew.
    @Benchmark
    public void idiomaticBaseline() {
        delta = DELTA;
        rig().crew().rows(idiomaticJob, x.length);
    }

    void accessorRows(int participant, int from, int to) {
        var position = positions[participant];
        var velocity = velocities[participant];
        var step = delta;
        for (var row = from; row < to; row++) {
            position.row(row);
            velocity.row(row);
            position.x(position.x() + velocity.dx() * step);
            position.y(position.y() + velocity.dy() * step);
        }
    }

    void fieldRows(int participant, int from, int to) {
        var position = positionFields[participant];
        var velocity = velocityFields[participant];
        var step = delta;
        for (var row = from; row < to; row++) {
            position.load(row);
            velocity.load(row);
            position.x(position.x() + velocity.dx() * step);
            position.y(position.y() + velocity.dy() * step);
            position.store();
        }
    }

    private void idiomaticRows(int participant, int from, int to) {
        var step = delta;
        for (var row = from; row < to; row++) {
            x[row] += dx[row] * step;
            y[row] += dy[row] * step;
        }
    }

    float[] accessorColumn() {
        return y;
    }

    float[] fieldColumn() {
        return fy;
    }
}
