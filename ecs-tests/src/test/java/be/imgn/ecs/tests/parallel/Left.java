package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.Reads;
import be.imgn.ecs.Writes;
import be.imgn.inject.Inject;

/// A host of `@Concurrent` with a heavy system declaring no access, independent of the other host's, and a system
/// writing the [Contention] key, which conflicts with the other host's.
public final class Left {

    private final Contention contention;

    /// Creates the host.
    ///
    /// @param contention the shared state
    @Inject
    public Left(Contention contention) {
        this.contention = contention;
    }

    @Concurrent
    @Reads({})
    void left() {
        contention.left();
    }

    @Concurrent
    @Writes(Contention.class)
    void first() {
        contention.enter();
    }
}
