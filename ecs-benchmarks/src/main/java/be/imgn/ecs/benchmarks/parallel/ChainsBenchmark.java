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

/// `ParallelScalingBenchmark`'s `chains` (milestone 11): 100k entities holding `Link0` to `Link3`, and sixteen
/// systems in sixteen hosts forming four chains of four, each chain writing its own component with the heavy body,
/// so the chains run side by side and each chain's steps in order (ideal speed-up 4). Accessor shape. Baseline:
/// chain `c` on crew thread `c mod P`, its four loops in order. Gates at every gated count P: `r(P) ≥ 0.90`,
/// `S_e(P) ≥ 0.90 × S_b(P)`, and `S_e(P) ≥ 0.95 × S_e(4)` above 4.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class ChainsBenchmark extends Participants {

    private static final int CHAINS = 4;
    private static final int STEPS = 4;

    @Param({"100000"})
    private int entities;

    @Param({"1", "2", "4", "8"})
    private int participants;

    private SystemGroup accessor = Harness.NO_GROUP;
    private float delta;
    private float[][] columns = new float[0][];
    private LoadView[][] views = new LoadView[0][];
    private final Crew.Job accessorJob = this::accessorChain;
    private final Crew.Job idiomaticJob = this::idiomaticChain;

    /// Creates the benchmark; called by JMH.
    public ChainsBenchmark() {}

    /// Builds the engine and the crew, the entities and the baselines' columns.
    @Setup
    public void setUp() {
        setUp(entities, participants);
    }

    void setUp(int entities, int participants) {
        var rig = new Rig(participants);
        rig(rig);
        Loads.spawn(rig.engine().world(), Loads.LINKS, entities);
        accessor = rig.engine().systems(Chained.class);
        columns = Loads.columns(CHAINS, entities);
        views = new LoadView[CHAINS][STEPS];
        for (var chain = 0; chain < CHAINS; chain++) {
            for (var step = 0; step < STEPS; step++) {
                views[chain][step] = new LoadView.Padded();
                views[chain][step].attach(columns[chain]);
            }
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

    /// The four hand-written chains, chain `c` on crew thread `c mod P`.
    @Benchmark
    public void accessorBaseline() {
        delta = DELTA;
        rig().crew().tasks(accessorJob, CHAINS);
    }

    /// The four idiomatic chains, chain `c` on crew thread `c mod P`.
    @Benchmark
    public void idiomaticBaseline() {
        delta = DELTA;
        rig().crew().tasks(idiomaticJob, CHAINS);
    }

    private void accessorChain(int participant, int chain, int end) {
        var n = columns[chain].length;
        var time = delta;
        for (var step = 0; step < STEPS; step++) {
            var link = views[chain][step];
            for (var row = 0; row < n; row++) {
                link.row(row);
                link.v(Kernels.heavy(link.v(), Kernels.FACTOR, Kernels.OFFSET, time));
            }
        }
    }

    private void idiomaticChain(int participant, int chain, int end) {
        var column = columns[chain];
        var time = delta;
        for (var step = 0; step < STEPS; step++) {
            for (var row = 0; row < column.length; row++) {
                column[row] = Kernels.heavy(column[row], Kernels.FACTOR, Kernels.OFFSET, time);
            }
        }
    }

    float[] column(int chain) {
        return columns[chain];
    }
}
