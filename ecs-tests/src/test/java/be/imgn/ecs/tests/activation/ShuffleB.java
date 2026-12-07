package be.imgn.ecs.tests.activation;

import be.imgn.ecs.Before;
import be.imgn.ecs.Writes;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// Two systems of [Shuffled]; the second runs before [ShuffleA]'s first.
@Singleton
public final class ShuffleB {

    private final Log log;

    /// Creates the host.
    ///
    /// @param log where its systems record
    @Inject
    public ShuffleB(Log log) {
        this.log = log;
    }

    @Shuffled
    @Writes(Log.class)
    void b1() {
        log.add("ShuffleB.b1");
    }

    @Shuffled
    @Before(value = ShuffleA.class, method = "a1")
    @Writes(Log.class)
    void b2() {
        log.add("ShuffleB.b2");
    }
}
