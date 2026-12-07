package be.imgn.ecs.benchmarks.parallel;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.benchmarks.Harness;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/// `ParallelScalingBenchmark`'s `coordination` (milestone 11): eight hosts with one no-op no-entity system each,
/// declaring `@Reads({})`, so the group has no edge: the library's fixed cost of a tick on its workers, gated in
/// absolute terms. `backToBack` ticks in a row, the workers spinning: at most 5 µs per tick at P = 4, 8 µs at P = 8.
/// `afterGap` busy-waits 1 ms before each tick, so the workers park: mean at most 30 µs at P = 4, 60 µs at P = 8,
/// p99 reported.
@State(Scope.Benchmark)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class CoordinationBenchmark extends Participants {

    private static final long GAP_NANOS = 1_000_000L;

    @Param({"4", "8"})
    private int participants;

    private SystemGroup group = Harness.NO_GROUP;

    /// Creates the benchmark; called by JMH.
    public CoordinationBenchmark() {}

    /// Builds the engine with its workers.
    @Setup
    public void setUp() {
        setUp(participants);
    }

    void setUp(int participants) {
        var rig = new Rig(participants);
        rig(rig);
        group = rig.engine().systems(Coordination.class);
    }

    /// Closes the engine.
    @TearDown
    public void tearDown() {
        close();
    }

    /// One tick, right after the previous one.
    @Benchmark
    @BenchmarkMode(Mode.AverageTime)
    public void backToBack() {
        group.tick(DELTA);
    }

    /// One tick after a 1 ms gap.
    ///
    /// @param gap the gap before the tick
    @Benchmark
    @BenchmarkMode(Mode.SampleTime)
    public void afterGap(Gap gap) {
        group.tick(DELTA);
    }

    /// The 1 ms busy-wait before each `afterGap` tick, so the workers have parked.
    @State(Scope.Thread)
    public static class Gap {

        /// Creates the state; called by JMH.
        public Gap() {}

        /// Busy-waits 1 ms.
        @Setup(Level.Invocation)
        public void await() {
            var end = System.nanoTime() + GAP_NANOS;
            while (System.nanoTime() < end) {
                Thread.onSpinWait();
            }
        }
    }
}
