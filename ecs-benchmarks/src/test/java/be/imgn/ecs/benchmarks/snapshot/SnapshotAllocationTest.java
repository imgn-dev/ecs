package be.imgn.ecs.benchmarks.snapshot;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.AllocationProbe;
import java.io.IOException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/// Writes and loads allocate nothing per entity: one operation at 1M entities allocates less than 1 KiB more than
/// one at 10k, counted exactly on the calling thread; loads go into worlds that already have the capacity.
class SnapshotAllocationTest {

    private static final int SMALL = 10_000;
    private static final int LARGE = 1_000_000;
    private static final long KIB = 1024;
    private static final int WARM_UP = 3;

    @ParameterizedTest
    @ValueSource(strings = {"accessor", "field"})
    void writesAndLoadsAllocateNothingPerEntity(String shape) throws IOException {
        var small = allocations(shape, SMALL);
        var large = allocations(shape, LARGE);
        for (var operation = 0; operation < small.length; operation++) {
            assertThat(large[operation] - small[operation])
                    .as("operation %d", operation)
                    .isLessThan(KIB);
        }
    }

    // The bytes of one write, one load into an emptied world and one into a world with residents.
    private static long[] allocations(String shape, int size) throws IOException {
        var benchmark = new SnapshotBenchmark();
        benchmark.setUp(shape, size);
        try {
            var target = new SnapshotBenchmark.Target();
            target.setUp(benchmark);
            var residents = new SnapshotBenchmark.Residents();
            residents.setUp(benchmark);
            for (var i = 0; i < WARM_UP; i++) {
                benchmark.write();
                target.empty();
                benchmark.readEmpty(target);
                residents.empty();
                benchmark.readNonEmpty(residents);
            }
            // Each operation is measured over up to ATTEMPTS runs and the smallest count kept, as AllocationProbe does:
            // the JVM's per-thread count is not exact under load, and an operation allocating per entity still counts
            // every time.
            var threads = AllocationProbe.threads();
            var write = Long.MAX_VALUE;
            var empty = Long.MAX_VALUE;
            var nonEmpty = Long.MAX_VALUE;
            for (var attempt = 0; attempt < AllocationProbe.ATTEMPTS; attempt++) {
                var before = threads.getCurrentThreadAllocatedBytes();
                benchmark.write();
                write = Math.min(write, threads.getCurrentThreadAllocatedBytes() - before);
                target.empty();
                before = threads.getCurrentThreadAllocatedBytes();
                benchmark.readEmpty(target);
                empty = Math.min(empty, threads.getCurrentThreadAllocatedBytes() - before);
                residents.empty();
                before = threads.getCurrentThreadAllocatedBytes();
                benchmark.readNonEmpty(residents);
                nonEmpty = Math.min(nonEmpty, threads.getCurrentThreadAllocatedBytes() - before);
            }
            return new long[] {write, empty, nonEmpty};
        } finally {
            benchmark.tearDown();
        }
    }
}
