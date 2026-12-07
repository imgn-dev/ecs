package be.imgn.ecs.benchmarks.values;

import static be.imgn.ecs.benchmarks.AllocationProbe.ENTITIES;
import static be.imgn.ecs.benchmarks.AllocationProbe.allocatedBytes;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ValuesAllocationTest {

    @Test
    void providedValuesAllocateNothing() {
        var benchmark = new ProvidedValueBenchmark();
        benchmark.setUp(ENTITIES);
        try {
            assertThat(allocatedBytes(benchmark::accessor)).isZero();
            assertThat(allocatedBytes(benchmark::field)).isZero();
            assertThat(allocatedBytes(benchmark::accessorHostField)).isZero();
            assertThat(allocatedBytes(benchmark::fieldHostField)).isZero();
        } finally {
            benchmark.tearDown();
        }
    }

    @Test
    void objectValuesAllocateNothing() {
        for (var nullable : new boolean[] {false, true}) {
            var benchmark = new ObjectValueBenchmark();
            benchmark.setUp(ENTITIES, nullable);
            try {
                assertThat(allocatedBytes(benchmark::accessor)).isZero();
                assertThat(allocatedBytes(benchmark::field)).isZero();
            } finally {
                benchmark.tearDown();
            }
        }
    }

    @Test
    void providerDispatchAllocatesNothing() {
        var benchmark = new ProviderDispatchBenchmark();
        benchmark.setUp();
        try {
            assertThat(allocatedBytes(benchmark::accessor)).isZero();
        } finally {
            benchmark.tearDown();
        }
    }
}
