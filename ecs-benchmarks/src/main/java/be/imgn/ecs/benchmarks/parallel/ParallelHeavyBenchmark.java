package be.imgn.ecs.benchmarks.parallel;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.components.Force;
import be.imgn.ecs.benchmarks.components.ForceFields;
import be.imgn.ecs.benchmarks.components.Particle;
import be.imgn.ecs.benchmarks.components.ParticleFields;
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

/// `ParallelScalingBenchmark`'s `parallelHeavy` (milestone 11): one `@Parallel` system doing sixteen dependent
/// multiply-add steps per entity, in each shape, with `participants` participants (the loop thread and its workers;
/// 1 is the engine without a thread factory), against hand-written loops of the same shape split into the engine's
/// chunks across a crew of as many threads, and the idiomatic parallel loop. Gates at every gated count P:
/// `r(P) ≥ 0.90` and `S_e(P) ≥ 0.90 × S_b(P)`.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class ParallelHeavyBenchmark extends Participants {

    private static final float START = 0.5f;
    private static final float FACTOR = 0.999f;
    private static final float OFFSET = 0.06f;

    @Param({"100000", "1000000"})
    private int entities;

    @Param({"1", "2", "4", "8"})
    private int participants;

    private SystemGroup accessor = Harness.NO_GROUP;
    private SystemGroup field = Harness.NO_GROUP;
    private float delta;
    private float[] x = new float[0];
    private float[] a = new float[0];
    private float[] b = new float[0];
    private float[] fx = new float[0];
    private float[] fa = new float[0];
    private float[] fb = new float[0];
    private ParticleView[] particles = new ParticleView[0];
    private ForceView[] forces = new ForceView[0];
    private ParticleFieldsView[] particleFields = new ParticleFieldsView[0];
    private ForceFieldsView[] forceFields = new ForceFieldsView[0];
    private final Crew.Job accessorJob = this::accessorRows;
    private final Crew.Job fieldJob = this::fieldRows;
    private final Crew.Job idiomaticJob = this::idiomaticRows;

    /// Creates the benchmark; called by JMH.
    public ParallelHeavyBenchmark() {}

    /// Builds the engine and the crew, the entities of both shapes and the baselines' columns.
    @Setup
    public void setUp() {
        setUp(entities, participants);
    }

    void setUp(int entities, int participants) {
        var rig = new Rig(participants);
        rig(rig);
        var world = rig.engine().world();
        var particle = world.newValue(Particle.class);
        var force = world.newValue(Force.class);
        var particleField = world.newValue(ParticleFields.class);
        var forceField = world.newValue(ForceFields.class);
        force.a(FACTOR);
        force.b(OFFSET);
        forceField.a = FACTOR;
        forceField.b = OFFSET;
        x = new float[entities];
        a = new float[entities];
        b = new float[entities];
        fx = new float[entities];
        fa = new float[entities];
        fb = new float[entities];
        particle.x(START);
        particleField.x = START;
        var accessorTemplate = world.template().with(particle).with(force).build();
        var fieldTemplate =
                world.template().with(particleField).with(forceField).build();
        for (var i = 0; i < entities; i++) {
            world.spawn(accessorTemplate);
            world.spawn(fieldTemplate);
            x[i] = START;
            fx[i] = START;
            a[i] = FACTOR;
            fa[i] = FACTOR;
            b[i] = OFFSET;
            fb[i] = OFFSET;
        }
        accessor = rig.engine().systems(HeavyAccessor.class);
        field = rig.engine().systems(HeavyField.class);
        particles = new ParticleView[participants];
        forces = new ForceView[participants];
        particleFields = new ParticleFieldsView[participants];
        forceFields = new ForceFieldsView[participants];
        for (var p = 0; p < participants; p++) {
            particles[p] = new ParticleView.Padded();
            particles[p].attach(x);
            forces[p] = new ForceView.Padded();
            forces[p].attach(a, b);
            particleFields[p] = new ParticleFieldsView.Padded();
            particleFields[p].attach(fx);
            forceFields[p] = new ForceFieldsView.Padded();
            forceFields[p].attach(fa, fb);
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

    private void accessorRows(int participant, int from, int to) {
        var particle = particles[participant];
        var force = forces[participant];
        var step = delta;
        for (var row = from; row < to; row++) {
            particle.row(row);
            force.row(row);
            particle.x(Kernels.heavy(particle.x(), force.a(), force.b(), step));
        }
    }

    private void fieldRows(int participant, int from, int to) {
        var particle = particleFields[participant];
        var force = forceFields[participant];
        var step = delta;
        for (var row = from; row < to; row++) {
            particle.load(row);
            force.load(row);
            particle.x(Kernels.heavy(particle.x(), force.a(), force.b(), step));
            particle.store();
        }
    }

    private void idiomaticRows(int participant, int from, int to) {
        var step = delta;
        for (var row = from; row < to; row++) {
            x[row] = Kernels.heavy(x[row], a[row], b[row], step);
        }
    }

    float[] accessorColumn() {
        return x;
    }

    float[] fieldColumn() {
        return fx;
    }
}
