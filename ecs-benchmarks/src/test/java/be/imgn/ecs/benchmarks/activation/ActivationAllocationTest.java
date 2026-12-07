package be.imgn.ecs.benchmarks.activation;

import static be.imgn.ecs.benchmarks.AllocationProbe.ENTITIES;
import static be.imgn.ecs.benchmarks.AllocationProbe.allocatedBytes;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ActivationAllocationTest {

    @Test
    void activationAllocatesNothing() {
        var benchmark = new ActivationBenchmark();
        benchmark.setUp(ENTITIES, 16);
        try {
            assertThat(allocatedBytes(benchmark::accessor)).isZero();
            assertThat(allocatedBytes(benchmark::field)).isZero();
            assertThat(allocatedBytes(benchmark::emptyGroup)).isZero();
        } finally {
            benchmark.tearDown();
        }
    }

    @Test
    void ownTicksAllocateNothing() {
        for (var standalone : new boolean[] {true, false}) {
            var benchmark = new SystemTickBenchmark();
            benchmark.setUp(ENTITIES, standalone);
            try {
                assertThat(allocatedBytes(benchmark::accessor)).isZero();
                assertThat(allocatedBytes(benchmark::field)).isZero();
            } finally {
                benchmark.tearDown();
            }
        }
        var own = new OwnTickBenchmark();
        own.setUp();
        try {
            assertThat(allocatedBytes(own::ownTick)).isZero();
            assertThat(allocatedBytes(own::groupTick)).isZero();
        } finally {
            own.tearDown();
        }
    }

    @Test
    void togglesAllocateNothing() {
        var benchmark = new ToggleBenchmark();
        benchmark.setUp();
        try {
            assertThat(allocatedBytes(benchmark::betweenTicks)).isZero();
            assertThat(allocatedBytes(benchmark::recorded)).isZero();
        } finally {
            benchmark.tearDown();
        }
    }
}
