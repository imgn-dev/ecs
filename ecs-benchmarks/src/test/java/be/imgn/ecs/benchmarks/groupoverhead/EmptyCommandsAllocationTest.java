package be.imgn.ecs.benchmarks.groupoverhead;

import static be.imgn.ecs.benchmarks.AllocationProbe.allocatedBytes;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EmptyCommandsAllocationTest {

    /// The workload's own count, smaller than the allocation tests' usual 1,000.
    private static final int ENTITIES = 100;

    private final EmptyCommandsBenchmark benchmark = new EmptyCommandsBenchmark();

    @AfterEach
    void tearDown() {
        benchmark.tearDown();
    }

    @ParameterizedTest
    @ValueSource(strings = {EmptyCommandsBenchmark.WITH, EmptyCommandsBenchmark.WITHOUT})
    void accessorAllocatesNothing(String commands) {
        benchmark.setUp(commands, ENTITIES);

        assertThat(allocatedBytes(benchmark::accessor)).isZero();
    }
}
