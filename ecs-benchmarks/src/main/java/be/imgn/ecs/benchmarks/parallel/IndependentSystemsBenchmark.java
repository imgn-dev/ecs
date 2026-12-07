package be.imgn.ecs.benchmarks.parallel;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.benchmarks.Harness;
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

/// `ParallelScalingBenchmark`'s `independentSystems` (milestone 11): 100k entities in one table holding `Load0` to
/// `Load15`, and sixteen systems in sixteen hosts, each writing its own component with the heavy body, so the
/// systems have no edge and run side by side on the participants. Accessor shape. Baseline: system `i` on crew
/// thread `i mod P`, then the barrier. Gates at every gated count P: `r(P) ≥ 0.90` and `S_e(P) ≥ 0.90 × S_b(P)`.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class IndependentSystemsBenchmark extends Participants {

    private static final int SYSTEMS = 16;

    @Param({"100000"})
    private int entities;

    @Param({"1", "2", "4", "8"})
    private int participants;

    private SystemGroup accessor = Harness.NO_GROUP;
    private float delta;
    private float[][] columns = new float[0][];
    private LoadView[] views = new LoadView[0];
    private final Crew.Job accessorJob = this::accessorSystem;
    private final Crew.Job idiomaticJob = this::idiomaticSystem;

    /// Creates the benchmark; called by JMH.
    public IndependentSystemsBenchmark() {}

    /// Builds the engine and the crew, the entities and the baselines' columns.
    @Setup
    public void setUp() {
        setUp(entities, participants);
    }

    void setUp(int entities, int participants) {
        var rig = new Rig(participants);
        rig(rig);
        Loads.spawn(rig.engine().world(), Loads.LOADS, entities);
        accessor = rig.engine().systems(Independent.class);
        columns = Loads.columns(SYSTEMS, entities);
        views = new LoadView[SYSTEMS];
        for (var i = 0; i < SYSTEMS; i++) {
            views[i] = new LoadView.Padded();
            views[i].attach(columns[i]);
        }
    }

    /// Stops the crew and closes the engine.
    @TearDown
    public void tearDown() {
        close();
    }

    /// One tick of the sixteen systems.
    @Benchmark
    public void accessor() {
        accessor.tick(DELTA);
    }

    /// The sixteen hand-written loops, loop `i` on crew thread `i mod P`.
    @Benchmark
    public void accessorBaseline() {
        delta = DELTA;
        rig().crew().tasks(accessorJob, SYSTEMS);
    }

    /// The sixteen idiomatic loops, loop `i` on crew thread `i mod P`.
    @Benchmark
    public void idiomaticBaseline() {
        delta = DELTA;
        rig().crew().tasks(idiomaticJob, SYSTEMS);
    }

    private void accessorSystem(int participant, int system, int end) {
        var load = views[system];
        var step = delta;
        for (int row = 0, n = columns[system].length; row < n; row++) {
            load.row(row);
            load.v(Kernels.heavy(load.v(), Kernels.FACTOR, Kernels.OFFSET, step));
        }
    }

    private void idiomaticSystem(int participant, int system, int end) {
        var column = columns[system];
        var step = delta;
        for (var row = 0; row < column.length; row++) {
            column[row] = Kernels.heavy(column[row], Kernels.FACTOR, Kernels.OFFSET, step);
        }
    }

    float[] column(int system) {
        return columns[system];
    }
}
