package be.imgn.ecs.benchmarks.parallel;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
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

/// `FalseSharingBenchmark` (milestone 11), with G1 (the Parallel collector in [FalseSharingParallelGcBenchmark]):
/// `parallelLight` at 1M entities (`light`) and `independentLight` at 100k (`independent`), in both shapes, at P = 4
/// and 8, against the padded hand-written baselines in the same variant. Variants: `asBuilt` (no forced collection),
/// `afterYoungGcs` (before each iteration, short-lived garbage until the young collector ran at least three times)
/// and `afterFullGc` (three `System.gc()` before each iteration). Gate, for every variant, collector and P: `r(P) ≥
/// 0.85`.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 1,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
public class FalseSharingBenchmark {

    private static final int LIGHT_ENTITIES = 1_000_000;
    private static final int INDEPENDENT_ENTITIES = 100_000;
    private static final int YOUNG_COLLECTIONS = 3;
    private static final int GARBAGE_BYTES = 1024;
    private static final long GARBAGE_LIMIT = 1L << 34;
    private static final int RING = 64;

    @Param({"light", "independent"})
    private String workload = "light";

    @Param({"asBuilt", "afterYoungGcs", "afterFullGc"})
    private String variant = "asBuilt";

    @Param({"4", "8"})
    private int participants;

    private final ParallelLightBenchmark light = new ParallelLightBenchmark();
    private final LightLoads independent = new LightLoads();
    private boolean isLight;
    // Where the garbage goes, so the allocation is not optimized away; the ring keeps it short-lived.
    private final Object[] ring = new Object[RING];

    /// Creates the benchmark; called by JMH.
    public FalseSharingBenchmark() {}

    /// Builds the workload's engine, crew and entities.
    @Setup
    public void setUp() {
        isLight = "light".equals(workload);
        if (isLight) {
            light.setUp(LIGHT_ENTITIES, participants);
        } else {
            independent.setUp(INDEPENDENT_ENTITIES, participants);
        }
    }

    /// Runs the variant's collections before an iteration.
    @Setup(Level.Iteration)
    public void collect() {
        if ("afterYoungGcs".equals(variant)) {
            youngCollections();
        } else if ("afterFullGc".equals(variant)) {
            for (var i = 0; i < YOUNG_COLLECTIONS; i++) {
                System.gc();
            }
        }
    }

    private void youngCollections() {
        var young = ManagementFactory.getGarbageCollectorMXBeans().stream()
                .filter(bean ->
                        bean.getName().contains("Young") || bean.getName().contains("Scavenge"))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No young collector"));
        var target = young.getCollectionCount() + YOUNG_COLLECTIONS;
        var allocated = 0L;
        while (count(young) < target) {
            ring[(int) (allocated / GARBAGE_BYTES) % RING] = new byte[GARBAGE_BYTES];
            allocated += GARBAGE_BYTES;
            if (allocated > GARBAGE_LIMIT) {
                throw new IllegalStateException("The young collector did not run " + YOUNG_COLLECTIONS + " times");
            }
        }
    }

    private static long count(GarbageCollectorMXBean bean) {
        return bean.getCollectionCount();
    }

    /// Stops the crew and closes the engine.
    @TearDown
    public void tearDown() {
        light.tearDown();
        independent.close();
    }

    /// One tick of the accessor-shape systems.
    @Benchmark
    public void accessor() {
        if (isLight) {
            light.accessor();
        } else {
            independent.accessor();
        }
    }

    /// The padded hand-written accessor-shape loops.
    @Benchmark
    public void accessorBaseline() {
        if (isLight) {
            light.accessorBaseline();
        } else {
            independent.accessorBaseline();
        }
    }

    /// One tick of the field-shape systems.
    @Benchmark
    public void field() {
        if (isLight) {
            light.field();
        } else {
            independent.field();
        }
    }

    /// The padded hand-written field-shape loops.
    @Benchmark
    public void fieldBaseline() {
        if (isLight) {
            light.fieldBaseline();
        } else {
            independent.fieldBaseline();
        }
    }
}
