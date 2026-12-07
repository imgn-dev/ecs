package be.imgn.ecs.benchmarks.values;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.inject.Injector;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/// Provider dispatch (milestone 6, `ProviderDispatchBenchmark`): one tick of a group of 16 providers, two of each
/// primitive kind, and 16 no-entity consumers, one per value. No component, so no shape: the accessor names alone.
/// `accessorBaseline` makes the same calls through an array of final subclasses with the same value slots. Gate:
/// `accessor` / `accessorBaseline` ≥ 0.90.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class ProviderDispatchBenchmark {

    private @Nullable Injector injector;
    private SystemGroup accessor = Harness.NO_GROUP;
    private Steps[] steps = new Steps[0];

    /// Creates the benchmark; called by JMH.
    public ProviderDispatchBenchmark() {}

    /// Builds the engine and the baseline's steps, which call the same host.
    @Setup
    public void setUp() {
        var injector = Injector.create();
        this.injector = injector;
        accessor = injector.getInstance(Engine.class).systems(Groups.Dispatch.class);
        steps = Steps.create(injector.getInstance(DispatchHost.class));
    }

    /// Closes the injector.
    @TearDown
    public void tearDown() {
        if (injector != null) {
            injector.close();
            injector = null;
        }
    }

    long sum() {
        if (injector == null) {
            throw new IllegalStateException("The benchmark is not set up");
        }
        return injector.getInstance(DispatchHost.class).sum();
    }

    /// One tick of the group.
    @Benchmark
    public void accessor() {
        accessor.tick(DELTA);
    }

    /// The same 32 calls through the array of steps.
    @Benchmark
    public void accessorBaseline() {
        for (var step : steps) {
            step.run();
        }
    }
}
