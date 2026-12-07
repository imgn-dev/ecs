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

/// `ParallelScalingBenchmark`'s `smallGroup` (milestone 11): milestone 1's `move`, not `@Parallel`, alone in a
/// parallel group at 10k entities, with `participants` participants. Gate: the tick with workers (P = 4 and 8) ≥
/// 0.90 × the tick of the same engine without workers (P = 1), the price every group pays once workers exist.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class SmallGroupBenchmark extends Participants {

    @Param({"10000"})
    private int entities;

    @Param({"1", "4", "8"})
    private int participants;

    private SystemGroup group = Harness.NO_GROUP;

    /// Creates the benchmark; called by JMH.
    public SmallGroupBenchmark() {}

    /// Builds the engine and the entities.
    @Setup
    public void setUp() {
        setUp(entities, participants);
    }

    void setUp(int entities, int participants) {
        var rig = new Rig(participants);
        rig(rig);
        var movers = new Movers(rig.engine().world());
        for (var i = 0; i < entities; i++) {
            movers.accessor(i);
        }
        group = rig.engine().systems(Lone.class);
    }

    /// Closes the engine.
    @TearDown
    public void tearDown() {
        close();
    }

    /// One tick of the group.
    @Benchmark
    public void tick() {
        group.tick(DELTA);
    }
}
