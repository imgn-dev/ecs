package be.imgn.ecs.benchmarks.commands;

import static be.imgn.ecs.benchmarks.AllocationProbe.ENTITIES;
import static be.imgn.ecs.benchmarks.AllocationProbe.allocatedBytes;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class CommandsAllocationTest {

    private final CommandsBenchmark benchmark = new CommandsBenchmark();

    @AfterEach
    void tearDown() {
        benchmark.tearDown();
    }

    @ParameterizedTest
    @EnumSource(Workload.class)
    void libraryAllocatesNothing(Workload workload) {
        benchmark.setUp(workload, ENTITIES);

        assertThat(allocatedBytes(benchmark::library)).isZero();
    }
}
