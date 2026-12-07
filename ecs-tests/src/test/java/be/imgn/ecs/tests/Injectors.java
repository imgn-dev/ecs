package be.imgn.ecs.tests;

import be.imgn.ecs.EngineConfig;
import be.imgn.inject.Injector;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/// Builds the injectors of the end-to-end tests, so that every suite runs in both modes: without workers, and, when
/// the system property [#WORKERS] is set (the `with-workers` Surefire execution), on that many workers from a
/// daemon [ThreadFactory]. Tests whose subject is the loop thread itself carry the JUnit tag `loop-thread` and run
/// without workers only.
public final class Injectors {

    /// The system property holding the number of workers the end-to-end tests run on.
    public static final String WORKERS = "ecs.tests.workers";

    private static final AtomicInteger THREADS = new AtomicInteger();

    private Injectors() {}

    /// Returns an injector for the configured mode.
    ///
    /// @return a new injector
    public static Injector create() {
        return builder().build();
    }

    /// Returns an injector builder for the configured mode, with [#config()] bound when workers are configured.
    ///
    /// @return a new builder
    public static Injector.Builder builder() {
        var builder = Injector.builder();
        if (workers() > 0) {
            builder.bind(EngineConfig.class, config());
        }
        return builder;
    }

    /// Returns the default engine configuration of the configured mode, for tests that bind their own.
    ///
    /// @return the defaults, with the configured workers
    public static EngineConfig config() {
        var workers = workers();
        return workers > 0 ? EngineConfig.defaults().workers(daemons(), workers) : EngineConfig.defaults();
    }

    /// Returns the number of workers the tests run on, 0 without the property.
    ///
    /// @return the configured worker count
    public static int workers() {
        return Integer.getInteger(WORKERS, 0);
    }

    /// Returns a factory of unstarted daemon threads, so an engine a test leaves open never keeps the JVM alive.
    ///
    /// @return a new thread factory
    public static ThreadFactory daemons() {
        return runnable -> {
            var thread = new Thread(runnable, "ecs-test-worker-" + THREADS.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
    }
}
