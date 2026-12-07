package be.imgn.ecs.benchmarks;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;

/// The benchmark allocation test's measurement, as `SpikeAllocationTest` makes it: the bytes the current thread
/// allocates over 2,000 operations after 20,000 of warm-up. It fails, never passing vacuously, unless the JVM
/// counts each thread's allocations and two consecutive readings agree.
///
/// The JVM's per-thread count is not exact under load: on this machine it was seen to move by 896 bytes between two
/// readings in a row, with no Java code of the thread running between them. So a window that reads a non-zero count
/// is measured again, up to [#ATTEMPTS] windows in a row, and the smallest count is returned. An operation that
/// allocates on every run, or on any period up to the window, allocates in every window and still fails; only a
/// one-time event outside the measured code is left out.
public final class AllocationProbe {

    /// The operations run before measuring, so every call site is compiled.
    public static final int WARM_UP = 20_000;

    /// The operations measured.
    public static final int MEASURED = 2_000;

    /// The entities of a workload in the allocation tests, unless the workload has fewer.
    public static final int ENTITIES = 1_000;

    /// The windows measured at most, and the pairs of readings taken at most to see the count agree with itself.
    public static final int ATTEMPTS = 3;

    private AllocationProbe() {}

    /// Returns the bytes the current thread allocates over [#MEASURED] runs of an operation, after [#WARM_UP] runs:
    /// the smallest count of up to [#ATTEMPTS] consecutive windows, `0` as soon as one window allocates nothing.
    ///
    /// @param operation the benchmark method, its state set up
    /// @return the bytes allocated while measuring
    public static long allocatedBytes(Runnable operation) {
        var threads = threads();
        for (var i = 0; i < WARM_UP; i++) {
            operation.run();
        }
        var smallest = Long.MAX_VALUE;
        for (var attempt = 0; attempt < ATTEMPTS && smallest != 0; attempt++) {
            var before = threads.getCurrentThreadAllocatedBytes();
            for (var i = 0; i < MEASURED; i++) {
                operation.run();
            }
            smallest = Math.min(smallest, threads.getCurrentThreadAllocatedBytes() - before);
        }
        return smallest;
    }

    /// Returns the JVM's thread bean, checked to count each thread's allocations, with two consecutive readings
    /// agreeing within [#ATTEMPTS] pairs.
    ///
    /// @return the thread bean
    public static ThreadMXBean threads() {
        var threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        assertThat(threads.isThreadAllocatedMemorySupported()).isTrue();
        assertThat(threads.isThreadAllocatedMemoryEnabled()).isTrue();
        var drift = Long.MAX_VALUE;
        for (var attempt = 0; attempt < ATTEMPTS && drift != 0; attempt++) {
            var first = threads.getCurrentThreadAllocatedBytes();
            drift = threads.getCurrentThreadAllocatedBytes() - first;
        }
        assertThat(drift).as("allocation between two readings").isZero();
        return threads;
    }
}
