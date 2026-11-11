package be.imgn.ecs.benchmarks;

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
import org.openjdk.jmh.annotations.Warmup;
import org.openjdk.jmh.infra.Blackhole;

/** Checks that JMH's generated sources compile under the parent's flags; replaced by the spike. */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(1)
@Warmup(iterations = 1, time = 1)
@Measurement(iterations = 1, time = 1)
public class PlaceholderBenchmark {

    /** The number of values summed. */
    @Param({"10"})
    private int size;

    private float[] values = new float[0];

    /** Creates the benchmark; called by JMH. */
    public PlaceholderBenchmark() {}

    /** Fills the values. */
    @Setup
    public void setUp() {
        values = new float[size];
        for (var i = 0; i < size; i++) {
            values[i] = i;
        }
    }

    /**
     * Sums the values.
     *
     * @param blackhole consumes the sum
     */
    @Benchmark
    public void sum(Blackhole blackhole) {
        var sum = 0f;
        for (var value : values) {
            sum += value;
        }
        blackhole.consume(sum);
    }
}
