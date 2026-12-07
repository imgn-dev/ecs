package be.imgn.ecs.benchmarks.activation;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.SystemHandle;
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

/// Toggling systems (milestone 5, `ToggleBenchmark`), reported without a ratio: `betweenTicks` deactivates and
/// activates a handle between ticks, `recorded` ticks a group whose system records one `commands.deactivate` and one
/// `commands.activate` of another per tick, applied at the flush.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class ToggleBenchmark {

    private @Nullable Injector injector;
    private @Nullable SystemHandle<ToggleHost> target;
    private SystemGroup group = Harness.NO_GROUP;

    /// Creates the benchmark; called by JMH.
    public ToggleBenchmark() {}

    /// Builds the engine, hands the target's handle to the recording host and looks the group up.
    @Setup
    public void setUp() {
        var injector = Injector.create();
        this.injector = injector;
        var engine = injector.getInstance(Engine.class);
        var target = engine.system(ToggleHost.class, "target");
        this.target = target;
        injector.getInstance(ToggleHost.class).toggled(target);
        group = engine.systems(ToggleGroup.class);
    }

    /// Closes the injector.
    @TearDown
    public void tearDown() {
        if (injector != null) {
            injector.close();
            injector = null;
        }
    }

    /// A deactivation and an activation between ticks.
    @Benchmark
    public void betweenTicks() {
        if (target == null) {
            throw new IllegalStateException("The benchmark is not set up");
        }
        target.deactivate();
        target.activate();
    }

    /// One tick recording a deactivation and an activation, applied at its flush.
    @Benchmark
    public void recorded() {
        group.tick(DELTA);
    }
}
