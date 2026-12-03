package be.imgn.ecs.benchmarks;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;

/// The benchmark allocation test's measurement, as `SpikeAllocationTest` makes it: the bytes the current thread
/// allocates over 2,000 operations after 20,000 of warm-up. It fails, never passing vacuously, unless the JVM
/// counts each thread's allocations and two consecutive readings agree.
public final class AllocationProbe {

    /// The operations run before measuring, so every call site is compiled.
    public static final int WARM_UP = 20_000;

    /// The operations measured.
    public static final int MEASURED = 2_000;

    /// The entities of a workload in the allocation tests, unless the workload has fewer.
    public static final int ENTITIES = 1_000;

    private AllocationProbe() {}

    /// Returns the bytes the current thread allocates over [#MEASURED] runs of an operation, after [#WARM_UP] runs.
    ///
    /// @param operation the benchmark method, its state set up
    /// @return the bytes allocated while measuring
    public static long allocatedBytes(Runnable operation) {
        var threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        assertThat(threads.isThreadAllocatedMemorySupported()).isTrue();
        assertThat(threads.isThreadAllocatedMemoryEnabled()).isTrue();
        var first = threads.getCurrentThreadAllocatedBytes();
        var second = threads.getCurrentThreadAllocatedBytes();
        assertThat(second - first).as("allocation between two readings").isZero();
        for (var i = 0; i < WARM_UP; i++) {
            operation.run();
        }

        var before = threads.getCurrentThreadAllocatedBytes();
        for (var i = 0; i < MEASURED; i++) {
            operation.run();
        }
        var after = threads.getCurrentThreadAllocatedBytes();
        return after - before;
    }
}
