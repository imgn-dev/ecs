package be.imgn.ecs.benchmarks.spike;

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

/**
 * The component-model spike (vision §10.1, milestone 1): one tick of each workload in the flyweight shape, the accessor
 * shape and an idiomatic loop over the same arrays. JMH forks every parameter combination separately, so the profile of
 * one workload never leaks into another.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class ComponentModelSpike {

    /** The delta of every tick: one frame at 60 Hz. */
    static final float DELTA = 1f / 60;

    @Param({"W1", "W2", "W3", "W4"})
    private Workload workload = Workload.W1;

    @Param({"10000", "100000", "1000000"})
    private int entities;

    private SpikeSystem flyweight = new IdiomaticMoveSystem(new StampCounter(), new SpikeTable[0]);
    private SpikeSystem accessor = flyweight;
    private SpikeSystem idiomatic = flyweight;

    /** Creates the benchmark; called by JMH. */
    public ComponentModelSpike() {}

    /** Builds the workload's tables and the system of each shape, after loading every accessor implementation. */
    @Setup
    public void setUp() {
        Implementors.load();
        var world = SpikeWorld.create(workload, entities);
        flyweight = world.flyweight();
        accessor = world.accessor();
        idiomatic = world.idiomatic();
    }

    /** One tick in the flyweight shape. */
    @Benchmark
    public void flyweight() {
        flyweight.run(DELTA);
    }

    /** One tick in the accessor shape. */
    @Benchmark
    public void accessor() {
        accessor.run(DELTA);
    }

    /** One tick of the idiomatic loop. */
    @Benchmark
    public void idiomatic() {
        idiomatic.run(DELTA);
    }
}
