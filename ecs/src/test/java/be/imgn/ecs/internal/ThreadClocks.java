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
}
