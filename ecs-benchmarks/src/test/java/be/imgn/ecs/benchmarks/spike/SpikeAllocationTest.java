package be.imgn.ecs.benchmarks.spike;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The spike's allocation rule, measured exactly: the bytes the benchmark thread allocates over ticks after warm-up.
 * JMH's {@code -prof gc} counts every thread, its own included, so it cannot tell 0 from its noise in slow cells.
 */
class SpikeAllocationTest {

    private static final int ENTITIES = 1_000;
    private static final int WARM_UP_TICKS = 20_000;
    private static final int MEASURED_TICKS = 2_000;

    static Stream<Arguments> cases() {
        return Arrays.stream(Workload.values())
                .flatMap(workload ->
                        Stream.of("flyweight", "accessor", "idiomatic").map(shape -> Arguments.of(workload, shape)));
    }

    @ParameterizedTest
    @MethodSource("cases")
    void ticksAllocateNothingOnTheBenchmarkThread(Workload workload, String shape) {
        var threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        assertThat(threads.isThreadAllocatedMemorySupported()).isTrue();
        assertThat(threads.isThreadAllocatedMemoryEnabled()).isTrue();
        var first = threads.getCurrentThreadAllocatedBytes();
        var second = threads.getCurrentThreadAllocatedBytes();
        assertThat(second - first).as("allocation between two readings").isZero();
        Implementors.load();
        var system = shape(shape).apply(SpikeWorld.create(workload, ENTITIES));
        for (var tick = 0; tick < WARM_UP_TICKS; tick++) {
            system.run(ComponentModelSpike.DELTA);
        }

        var before = threads.getCurrentThreadAllocatedBytes();
        for (var tick = 0; tick < MEASURED_TICKS; tick++) {
            system.run(ComponentModelSpike.DELTA);
        }
        var after = threads.getCurrentThreadAllocatedBytes();

        assertThat(after - before).isZero();
    }

    private static Function<SpikeWorld, SpikeSystem> shape(String name) {
        return switch (name) {
            case "flyweight" -> SpikeWorld::flyweight;
            case "accessor" -> SpikeWorld::accessor;
            default -> SpikeWorld::idiomatic;
        };
    }
}
