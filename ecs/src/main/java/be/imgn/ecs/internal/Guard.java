package be.imgn.ecs.internal;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import org.jspecify.annotations.Nullable;

/// Runs a participant's work and keeps what it throws, as an executor does for its tasks: through a [FutureTask]
/// reused by [FutureTask#runAndReset()], which allocates nothing while runs return normally. A run that throws leaves
/// its throwable as [#run()]'s result, and the guard takes a new task for the next run.
///
/// It lets a worker report any throwable of a system (an [Error] included) to the thread that ticks without dying.
final class Guard {

    private final Runnable work;
    private Task task;

    /// Creates a guard of some work, which reads what to run from fields its owner sets before each [#run()].
    Guard(Runnable work) {
        this.work = work;
        task = new Task(work);
    }

    /// Runs the work.
    ///
    /// @return the throwable it threw, or `null` if it returned normally
    @Nullable
    Throwable run() {
        if (task.step()) {
            return null;
        }
        var failure = task.failure();
        task = new Task(work);
        return failure;
    }

    private static final class Task extends FutureTask<Void> {

        Task(Runnable work) {
            super(work, null);
        }

        boolean step() {
            return runAndReset();
        }

        @Nullable
        Throwable failure() {
            try {
                get();
                return null;
            } catch (ExecutionException e) {
                return e.getCause();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return e;
            }
        }
    }
}
