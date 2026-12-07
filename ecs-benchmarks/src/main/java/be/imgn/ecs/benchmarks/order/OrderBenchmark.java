package be.imgn.ecs.benchmarks.order;

import be.imgn.ecs.internal.Schedule;
import be.imgn.ecs.spi.OrderingConstraint;
import be.imgn.ecs.spi.PhaseDescriptor;
import be.imgn.ecs.spi.SystemInfo;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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

/// The defined order (milestone 4, `OrderBenchmark`): one computation of [Schedule], engine-build checks included,
/// over a synthetic group of `entities` systems in 6 phases (the main phase, three before it and two after it, chained)
/// with two ordering constraints per system, each naming an earlier system of its phase precisely. Not on the hot
/// path: single-shot after warm-up, allocation reported only. Gate: under 10 ms for 10,000 systems.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.SingleShotTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 50)
@Measurement(iterations = 50)
public class OrderBenchmark {

    /// The group of the synthetic systems.
    static final String GROUP = "synthetic.Group";

    /// The phases of the group, in their order; the main phase is the group itself.
    static final List<String> PHASES = List.of(
            "synthetic.First", "synthetic.Second", "synthetic.Third", GROUP, "synthetic.Late", "synthetic.Last");

    private static final int SYSTEMS_PER_HOST = 10;

    /// The number of systems; named `entities` so the report keys its cells as the others'.
    @Param({"1000", "10000"})
    private int entities;

    private List<SystemInfo> systems = List.of();
    private List<PhaseDescriptor> descriptors = List.of();

    /// Creates the benchmark; called by JMH.
    public OrderBenchmark() {}

    /// Builds the systems' metadata and the phase descriptors.
    @Setup
    public void setUp() {
        setUp(entities);
    }

    void setUp(int count) {
        systems = systems(count);
        descriptors = descriptors();
    }

    /// Computes the defined order of the group.
    ///
    /// @return the schedule, so the computation is not eliminated
    @Benchmark
    public Schedule order() {
        return new Schedule(systems, descriptors);
    }

    // System i is method i % 10 of host i / 10, in phase i % 6, after systems i - 6 and i - 12 when they exist:
    // earlier systems of the same phase, so the constraints never contradict the phase order.
    static List<SystemInfo> systems(int count) {
        var systems = new ArrayList<SystemInfo>(count);
        for (var i = 0; i < count; i++) {
            var constraints = new ArrayList<OrderingConstraint>(2);
            for (var back = PHASES.size(); back <= 2 * PHASES.size(); back += PHASES.size()) {
                if (i - back >= 0) {
                    constraints.add(new OrderingConstraint(false, host(i - back), method(i - back)));
                }
            }
            var info = new SystemInfo(host(i), method(i), i % SYSTEMS_PER_HOST, GROUP);
            var phase = PHASES.get(i % PHASES.size());
            if (!phase.equals(GROUP)) {
                info = info.withPhase(phase);
            }
            systems.add(info.withConstraints(constraints.toArray(OrderingConstraint[]::new)));
        }
        return systems;
    }

    // Each phase but the main one, after the phase before it in PHASES and before the one after it.
    static List<PhaseDescriptor> descriptors() {
        var descriptors = new ArrayList<PhaseDescriptor>();
        for (var i = 0; i < PHASES.size(); i++) {
            var phase = PHASES.get(i);
            if (!phase.equals(GROUP)) {
                var after = i == 0 ? List.<String>of() : List.of(PHASES.get(i - 1));
                var before = i + 1 == PHASES.size() ? List.<String>of() : List.of(PHASES.get(i + 1));
                descriptors.add(new Descriptor(phase, before, after));
            }
        }
        return descriptors;
    }

    private static String host(int system) {
        return String.format(Locale.ROOT, "synthetic.Host%05d", system / SYSTEMS_PER_HOST);
    }

    private static String method(int system) {
        return "system" + system % SYSTEMS_PER_HOST;
    }

    private static final class Descriptor extends PhaseDescriptor {
        Descriptor(String phase, List<String> before, List<String> after) {
            super(phase, GROUP, before, after);
        }
    }
}
