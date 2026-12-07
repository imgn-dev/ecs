package be.imgn.ecs.benchmarks.spike;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.AllocationProbe;
import java.util.Arrays;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/// The spike's allocation rule, measured exactly through [AllocationProbe]: the bytes the benchmark thread allocates
/// over ticks after warm-up. JMH's `-prof gc` counts every thread, its own included, so it cannot tell 0 from its
/// noise in slow cells.
class SpikeAllocationTest {

    private static final int ENTITIES = 1_000;

    static Stream<Arguments> cases() {
        return Arrays.stream(Workload.values())
                .flatMap(workload ->
                        Stream.of("flyweight", "accessor", "idiomatic").map(shape -> Arguments.of(workload, shape)));
    }

    @ParameterizedTest
    @MethodSource("cases")
    void ticksAllocateNothingOnTheBenchmarkThread(Workload workload, String shape) {
        Implementors.load();
        var system = shape(shape).apply(SpikeWorld.create(workload, ENTITIES));

        assertThat(AllocationProbe.allocatedBytes(() -> system.run(ComponentModelSpike.DELTA)))
                .isZero();
    }

    private static Function<SpikeWorld, SpikeSystem> shape(String name) {
        return switch (name) {
            case "flyweight" -> SpikeWorld::flyweight;
            case "accessor" -> SpikeWorld::accessor;
            default -> SpikeWorld::idiomatic;
        };
    }
}
