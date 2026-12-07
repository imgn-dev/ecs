package be.imgn.ecs.internal;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadFactory;
import org.jspecify.annotations.Nullable;

/// An engine's worker threads, from the user's factory: created when the engine is built, stopped and joined by
/// [#stop()].
///
/// Each thread from the factory is checked (not `null`, a platform thread, not started), started, and creates its
/// instances of every `@Parallel` system on its own thread, one worker at a time while the thread building the engine
/// waits, so registrations in the world are never concurrent; then it runs the scheduler's worker loop. A failure
/// stops and joins every started worker before engine build rethrows it.
final class Workers {

    private final ParallelTick tick;
    private final Thread[] threads;
    private boolean stopped;

    private Workers(ParallelTick tick, Thread[] threads) {
        this.tick = tick;
        this.threads = threads;
    }

    /// Creates and starts the workers of a scheduler, each running a setup on its own thread first.
    ///
    /// @param tick the scheduler, which knows the number of workers
    /// @param factory the user's thread factory
    /// @param setup what each worker does on its thread before its loop: creating its instances
    /// @throws IllegalStateException if the factory returns `null`, a virtual thread or a started thread, or if a
    /// worker's setup throws; every started worker is joined first
    static Workers start(ParallelTick tick, ThreadFactory factory, Setup setup) {
        var threads = new Thread[tick.participants() - 1];
        var workers = new Workers(tick, threads);
        var started = false;
        try {
            for (var w = 0; w < threads.length; w++) {
                var worker = w;
                var handshake = new Handshake();
                var thread = factory.newThread(() -> {
                    var failure = new Guard(() -> setup.run(worker)).run();
                    if (failure != null) {
                        handshake.fail(failure);
                        return;
                    }
                    handshake.done();
                    tick.work(worker + 1);
                });
                check(factory, worker, thread);
                threads[worker] = thread;
                tick.worker(worker, thread);
                thread.start();
                handshake.await(worker);
            }
            started = true;
        } finally {
            if (!started) {
                workers.stop();
            }
        }
        return workers;
    }

    private static void check(ThreadFactory factory, int worker, @Nullable Thread thread) {
        if (thread == null) {
            throw new IllegalStateException("The ThreadFactory " + factory + " returned null for worker " + worker);
        }
        if (thread.isVirtual()) {
            throw new IllegalStateException("The ThreadFactory " + factory + " returned a virtual thread for worker "
                    + worker + ": workers are platform threads");
        }
        if (thread.getState() != Thread.State.NEW) {
            throw new IllegalStateException("The ThreadFactory " + factory + " returned a started thread for worker "
                    + worker + ": it must return a new thread running the task it is given");
        }
    }

    /// Runs the rest of engine build once the workers run: if it throws, stops and joins them first, since the engine
    /// is then never returned, so never closed.
    ///
    /// @param build the rest of engine build
    void buildOrStop(Runnable build) {
        var built = false;
        try {
            build.run();
            built = true;
        } finally {
            if (!built) {
                stop();
            }
        }
    }

    /// Stops and joins every started worker; idempotent.
    void stop() {
        if (stopped) {
            return;
        }
        stopped = true;
        tick.stop();
        var interrupted = false;
        for (var thread : threads) {
            if (thread == null || thread.getState() == Thread.State.NEW) {
                continue;
            }
            while (true) {
                try {
                    thread.join();
                    break;
                } catch (InterruptedException e) {
                    interrupted = true;
                }
            }
        }
        if (interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    /// Returns the worker threads; for tests.
    Thread[] threads() {
        return threads.clone();
    }

    /// What a worker does on its own thread before its loop.
    @FunctionalInterface
    interface Setup {

        /// Runs the setup of a worker.
        ///
        /// @param worker the worker, from 0
        void run(int worker);
    }

    // The engine build waits for each worker's setup before it starts the next one.
    private static final class Handshake {
        private final CountDownLatch latch = new CountDownLatch(1);
        private volatile @Nullable Throwable failure;

        void done() {
            latch.countDown();
        }

        void fail(Throwable failure) {
            this.failure = failure;
            latch.countDown();
        }

        void await(int worker) {
            try {
                latch.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while worker " + worker + " started", e);
            }
            var failure = this.failure;
            if (failure != null) {
                throw new IllegalStateException(
                        "Worker " + worker + " failed to create its instances: " + failure, failure);
            }
        }
    }
}
