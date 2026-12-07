package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.Reads;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import org.jspecify.annotations.Nullable;

/// The provider of [Beat] in `@Fanout`, declaring no other access: an increasing beat once a test starts it, with the
/// thread it ran on, kept in plain fields that the provider-before-consumer edge must make visible to [Coda].
@Singleton
public final class Beats {

    private static final long PROVIDING_NANOS = 20_000;

    private volatile boolean beating;
    private int provided;
    private @Nullable Thread provider;

    /// Creates the host.
    @Inject
    public Beats() {}

    /// Makes the provider provide an increasing beat.
    public void start() {
        beating = true;
    }

    boolean beating() {
        return beating;
    }

    int provided() {
        return provided;
    }

    @Nullable
    Thread provider() {
        return provider;
    }

    @Fanout
    @Reads({})
    @Beat
    int provide() {
        if (!beating) {
            return 0;
        }
        Spin.nanos(PROVIDING_NANOS);
        provider = Thread.currentThread();
        provided++;
        return provided;
    }
}
