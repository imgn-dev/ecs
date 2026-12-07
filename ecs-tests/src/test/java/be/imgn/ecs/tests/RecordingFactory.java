package be.imgn.ecs.tests;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadFactory;

/// A factory of unstarted daemon platform threads that records them, so a test can tell the workers from the loop
/// thread, join them, or count their allocations.
final class RecordingFactory implements ThreadFactory {

    private final List<Thread> threads = new ArrayList<>();

    @Override
    public synchronized Thread newThread(Runnable task) {
        var thread = Thread.ofPlatform()
                .daemon()
                .name("ecs-recorded-worker-" + threads.size())
                .unstarted(task);
        threads.add(thread);
        return thread;
    }

    /// Returns the threads created so far.
    ///
    /// @return a copy of the threads
    synchronized List<Thread> threads() {
        return List.copyOf(threads);
    }
}
