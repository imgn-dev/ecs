package be.imgn.ecs.internal;

import java.lang.reflect.Method;

/// The CPU time and allocated bytes of any thread, read reflectively: the module does not read the management
/// modules, so it adds them at run time.
final class ThreadClocks {
    private final Object bean;
    private final Method cpuTime;
    private final Method allocated;

    ThreadClocks() throws ReflectiveOperationException {
        var module = ThreadClocks.class.getModule();
        ModuleLayer.boot().findModule("java.management").ifPresent(module::addReads);
        ModuleLayer.boot().findModule("jdk.management").ifPresent(module::addReads);
        bean = Class.forName("java.lang.management.ManagementFactory")
                .getMethod("getThreadMXBean")
                .invoke(null);
        cpuTime = Class.forName("java.lang.management.ThreadMXBean").getMethod("getThreadCpuTime", long.class);
        allocated = Class.forName("com.sun.management.ThreadMXBean").getMethod("getThreadAllocatedBytes", long.class);
    }

    long cpuTime(Thread thread) throws ReflectiveOperationException {
        return (long) cpuTime.invoke(bean, thread.threadId());
    }

    long allocated(Thread thread) throws ReflectiveOperationException {
        return (long) allocated.invoke(bean, thread.threadId());
    }
}
