package be.imgn.ecs.internal;

import java.lang.invoke.MethodHandleProxies;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.function.LongUnaryOperator;

/// The CPU time and allocated bytes of any thread, read through method handles: the module does not read the
/// management modules, and `com.sun.management` is exported unconditionally, so the public lookup reaches it.
///
/// A read allocates nothing, so reading the counters inside a measured window counts no bytes of its own: the handles
/// are exact, so no call boxes or builds an argument array. They are warmed up once, when the class is initialized,
/// past the point where the JDK customizes a much-used method handle by generating bytecode on the calling thread,
/// which would otherwise land in whichever measured window reaches that call count.
final class ThreadClocks {
    private static final int WARM_UP = 1_000;
    private static final int WINDOWS = 3;
    private static final LongUnaryOperator CPU_TIME;
    private static final LongUnaryOperator ALLOCATED;

    static {
        try {
            var lookup = MethodHandles.publicLookup();
            var threads = Class.forName("java.lang.management.ThreadMXBean");
            var bean = Class.forName("java.lang.management.ManagementFactory")
                    .getMethod("getThreadMXBean")
                    .invoke(null);
            var read = MethodType.methodType(long.class, long.class);
            CPU_TIME = MethodHandleProxies.asInterfaceInstance(
                    LongUnaryOperator.class,
                    lookup.findVirtual(threads, "getThreadCpuTime", read).bindTo(bean));
            ALLOCATED = MethodHandleProxies.asInterfaceInstance(
                    LongUnaryOperator.class,
                    lookup.findVirtual(
                                    Class.forName("com.sun.management.ThreadMXBean"), "getThreadAllocatedBytes", read)
                            .bindTo(bean));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
        var id = Thread.currentThread().threadId();
        var last = 0L;
        for (var i = 0; i < WARM_UP; i++) {
            last = Math.max(last, CPU_TIME.applyAsLong(id) + ALLOCATED.applyAsLong(id));
        }
        if (last < 0) {
            throw new ExceptionInInitializerError("The thread counters are not supported");
        }
    }

    long cpuTime(Thread thread) {
        return CPU_TIME.applyAsLong(thread.threadId());
    }

    long allocated(Thread thread) {
        return ALLOCATED.applyAsLong(thread.threadId());
    }

    /// Returns the bytes the current thread allocates running an action: the smallest count of up to [#WINDOWS]
    /// consecutive runs, `0` as soon as one run allocates nothing.
    ///
    /// The JVM's per-thread count is not exact under load: it was seen to move by 896 bytes between two
    /// readings in a row, with no Java code of the thread running between them. An action that allocates on
    /// every run allocates in every window and still counts; only a one-time event outside the action is left
    /// out. The action must leave the state it measures ready for its next run.
    ///
    /// @param action the measured code
    /// @return the bytes allocated
    /// @throws Exception what the action throws
    long allocatedQuietly(Action action) throws Exception {
        var thread = Thread.currentThread();
        var smallest = Long.MAX_VALUE;
        for (var window = 0; window < WINDOWS && smallest != 0; window++) {
            var before = allocated(thread);
            action.run();
            smallest = Math.min(smallest, allocated(thread) - before);
        }
        return smallest;
    }

    /// Code whose allocation is measured.
    @FunctionalInterface
    interface Action {
        /// Runs the code once.
        ///
        /// @throws Exception what the code throws
        void run() throws Exception;
    }
}
