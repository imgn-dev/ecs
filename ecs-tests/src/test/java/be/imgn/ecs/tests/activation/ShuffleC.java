package be.imgn.ecs.tests.activation;

import be.imgn.ecs.After;
import be.imgn.ecs.Writes;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// Two systems of [Shuffled]; the second runs after every system of [ShuffleB].
@Singleton
public final class ShuffleC {

    private final Log log;

    /// Creates the host.
    ///
    /// @param log where its systems record
    @Inject
    public ShuffleC(Log log) {
        this.log = log;
    }

    @Shuffled
    @Writes(Log.class)
    void c1() {
        log.add("ShuffleC.c1");
    }

    @Shuffled
    @After(ShuffleB.class)
    @Writes(Log.class)
    void c2() {
        log.add("ShuffleC.c2");
    }
}
