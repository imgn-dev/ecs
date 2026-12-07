package be.imgn.ecs.benchmarks.activation;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.Movers;
import be.imgn.inject.Injector;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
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

/// Active flags (milestone 5, `ActivationBenchmark`): one tick of a group of 32 per-entity systems, each W1's
/// `move`, with `inactive` of them deactivated through their handles (every second one for 16, all for 32). The
/// baselines run the same hand-written loops of each shape, or the idiomatic loops, each behind one `boolean` check.
/// Gates: `accessor` / `accessorBaseline` and `field` / `fieldBaseline` ≥ 0.95 with 0 and 16 inactive; with all 32
/// inactive, (`accessor` − `emptyGroup`) / 32 ≤ 2 ns per inactive system, `emptyGroup` being the tick of an empty
/// group.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class ActivationBenchmark {

    @Param({"10000", "100000"})
    private int entities;

    @Param({"0", "16", "32"})
    private int inactive;

    private @Nullable Injector injector;
    private SystemGroup accessor = Harness.NO_GROUP;
    private SystemGroup field = Harness.NO_GROUP;
    private SystemGroup empty = Harness.NO_GROUP;
    private @Nullable Baselines baselines;

    /// Creates the benchmark; called by JMH.
    public ActivationBenchmark() {}

    /// Builds the engine and the entities of both shapes, then deactivates the systems and their baselines' loops.
    @Setup
    public void setUp() {
        setUp(entities, inactive);
    }

    void setUp(int entities, int inactive) {
        var injector = Injector.create();
        this.injector = injector;
        var engine = injector.getInstance(Engine.class);
        var movers = new Movers(engine.world());
        for (var i = 0; i < entities; i++) {
            movers.accessor(i);
            movers.field(i);
        }
        accessor = engine.systems(ActivationAccessor.class);
        field = engine.systems(ActivationField.class);
        empty = engine.systems(EmptyGroup.class);
        var baselines = injector.getInstance(Baselines.class);
        this.baselines = baselines;
        for (var i = 0; i < Baselines.ACTIVATION; i++) {
            if (deactivated(i, inactive)) {
                var method = String.format(Locale.ROOT, "m%02d", i);
                engine.system(AccessorHost.class, method).deactivate();
                engine.system(FieldHost.class, method).deactivate();
                baselines.accessor().deactivate(i);
                baselines.field().deactivate(i);
                baselines.idiomatic().deactivate(i);
            }
        }
    }

    /// Whether system `index` is deactivated when `inactive` of the 32 are: every second one for 16, all for 32.
    static boolean deactivated(int index, int inactive) {
        return inactive == Baselines.ACTIVATION || (inactive > 0 && index % (Baselines.ACTIVATION / inactive) == 1);
    }

    /// Closes the injector.
    @TearDown
    public void tearDown() {
        if (injector != null) {
            injector.close();
            injector = null;
        }
    }

    private Baselines baselines() {
        if (baselines == null) {
            throw new IllegalStateException("The benchmark is not set up");
        }
        return baselines;
    }

    /// One tick of the accessor-shape group.
    @Benchmark
    public void accessor() {
        accessor.tick(DELTA);
    }

    /// One run of the accessor-shape loops behind their checks.
    @Benchmark
    public void accessorBaseline() {
        baselines().accessor().run(DELTA);
    }

    /// One tick of the field-shape group.
    @Benchmark
    public void field() {
        field.tick(DELTA);
    }

    /// One run of the field-shape loops behind their checks.
    @Benchmark
    public void fieldBaseline() {
        baselines().field().run(DELTA);
    }

    /// One run of the idiomatic loops behind their checks.
    @Benchmark
    public void idiomaticBaseline() {
        baselines().idiomatic().run(DELTA);
    }

    /// One tick of a group without systems.
    @Benchmark
    public void emptyGroup() {
        empty.tick(DELTA);
    }
}
