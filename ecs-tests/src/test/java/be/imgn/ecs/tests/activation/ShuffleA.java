package be.imgn.ecs.tests.activation;

import be.imgn.ecs.After;
import be.imgn.ecs.Writes;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// Two systems of [Shuffled]; the first runs after [ShuffleB]'s second and [ShuffleC]'s first.
@Singleton
public final class ShuffleA {

    private final Log log;

    /// Creates the host.
    ///
    /// @param log where its systems record
    @Inject
    public ShuffleA(Log log) {
        this.log = log;
    }

    @Shuffled
    @After(value = ShuffleC.class, method = "c1")
    @Writes(Log.class)
    void a1() {
        log.add("ShuffleA.a1");
    }

    @Shuffled
    @Writes(Log.class)
    void a2() {
        log.add("ShuffleA.a2");
    }
}
