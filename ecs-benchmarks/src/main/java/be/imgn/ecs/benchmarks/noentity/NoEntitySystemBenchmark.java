package be.imgn.ecs.benchmarks.noentity;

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

/// Dispatch of no-entity systems (milestone 4, `NoEntitySystemBenchmark`): one tick of a group of 64 no-entity
/// systems, each incrementing a host counter. No component, so no shape: the accessor names alone. `accessorBaseline`
/// calls 64 hand-written final subclasses of an abstract class in order; `idiomaticBaseline` calls the 64 host
/// methods from one method. Gate: `accessor` / `accessorBaseline` ≥ 0.90; the per-system dispatch cost is reported.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class NoEntitySystemBenchmark {

    private @Nullable Injector injector;
    private SystemGroup accessor = Harness.NO_GROUP;
    private Step[] steps = new Step[0];
    private IdiomaticBaseline idiomatic = new IdiomaticBaseline(new Counters());
    private Counters host = new Counters();

    /// Creates the benchmark; called by JMH.
    public NoEntitySystemBenchmark() {}

    /// Builds the engine and the baselines, which call the same host as the generated systems.
    @Setup
    public void setUp() {
        var injector = Injector.create();
        this.injector = injector;
        accessor = injector.getInstance(Engine.class).systems(NoEntityGroup.class);
        host = injector.getInstance(Counters.class);
        steps = Step.create(host);
        idiomatic = new IdiomaticBaseline(host);
    }

    /// Closes the injector.
    @TearDown
    public void tearDown() {
        if (injector != null) {
            injector.close();
            injector = null;
        }
    }

    /// Returns the sum of the host's counters; for the equivalence test.
    long total() {
        return host.total();
    }

    /// One tick of the group of 64 generated systems.
    @Benchmark
    public void accessor() {
        accessor.tick(DELTA);
    }

    /// One run of each of the 64 hand-written steps, through the abstract class.
    @Benchmark
    public void accessorBaseline() {
        for (var step : steps) {
            step.run(DELTA);
        }
    }

    /// One call of each of the 64 host methods, from one method.
    @Benchmark
    public void idiomaticBaseline() {
        idiomatic.run();
    }
}
