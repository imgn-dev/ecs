package be.imgn.ecs.benchmarks.parallel;

import org.jspecify.annotations.Nullable;

/// The state the parallel benchmarks share: the [Rig] of a trial, closed at its end.
abstract class Participants {

    private @Nullable Rig rig;

    /// Creates the state.
    Participants() {}

    /// Sets the rig of the trial.
    ///
    /// @param rig the rig
    final void rig(Rig rig) {
        this.rig = rig;
    }

    /// Returns the rig of the trial.
    ///
    /// @return the rig
    /// @throws IllegalStateException before setup or after teardown
    final Rig rig() {
        var current = rig;
        if (current == null) {
            throw new IllegalStateException("No rig: the trial is not set up");
        }
        return current;
    }

    /// Closes the rig.
    final void close() {
        var current = rig;
        if (current != null) {
            current.close();
            rig = null;
        }
    }
}
