package be.imgn.ecs.internal;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import org.jspecify.annotations.Nullable;

/// The task of a [Guard], reused by [FutureTask#runAndReset()], which writes its state and runner on every run: the
/// padding of its final subclass [PaddedGuardTask] lies after its fields. Its JDK superclass's fields come first, so
/// it has no padding before them; what is allocated before it is its participant's [Guard] and the scheduler's step,
/// which no other participant writes, or another padded object's trailing padding.
abstract class GuardTask extends FutureTask<Void> {

    GuardTask(Runnable work) {
        super(work, null);
    }

    /// Runs the work; returns whether it returned normally, the task being reset for the next run.
    final boolean step() {
        return runAndReset();
    }

    /// Returns the throwable of a run that did not return normally.
    @Nullable
    final Throwable failure() {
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
