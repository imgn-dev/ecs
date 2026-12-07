package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Engine;
import be.imgn.ecs.EngineConfig;
import be.imgn.inject.Injector;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/// An engine with `participants - 1` workers, the hand-written baselines' crew of the same size, and every thread
/// either started, so the allocation tests can read each participant's allocated bytes.
final class Rig implements AutoCloseable {

    private static final AtomicInteger THREADS = new AtomicInteger();

    private final List<Thread> threads = new CopyOnWriteArrayList<>();
    private final Injector injector;
    private final Engine engine;
    private final Crew crew;

    /// Builds the engine and starts the crew.
    ///
    /// @param participants the loop thread and the workers; 1 builds an engine without a thread factory
    Rig(int participants) {
        var config = participants == 1
                ? EngineConfig.defaults()
                : EngineConfig.defaults().workers(factory("ecs-worker-"), participants - 1);
        injector = Injector.builder().bind(EngineConfig.class, config).build();
        engine = injector.getInstance(Engine.class);
        crew = new Crew(participants, factory("baseline-"));
    }

    private ThreadFactory factory(String prefix) {
        return runnable -> {
            var thread = new Thread(runnable, prefix + THREADS.incrementAndGet());
            thread.setDaemon(true);
            threads.add(thread);
            return thread;
        };
    }

    /// Returns the engine.
    ///
    /// @return the engine
    Engine engine() {
        return engine;
    }

    /// Returns the baselines' crew.
    ///
    /// @return the crew
    Crew crew() {
        return crew;
    }

    /// Returns every thread the engine and the crew started.
    ///
    /// @return the threads
    List<Thread> threads() {
        return List.copyOf(threads);
    }

    /// Stops the crew and closes the injector, which joins the workers.
    @Override
    public void close() {
        crew.close();
        injector.close();
    }
}
