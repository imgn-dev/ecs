package be.imgn.ecs.tests.activation;

import be.imgn.ecs.Interval;
import be.imgn.ecs.Writes;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// An interval system of [Counted].
@Singleton
public final class Pulse {

    private final Log log;

    /// Creates the host.
    ///
    /// @param log where its system records
    @Inject
    public Pulse(Log log) {
        this.log = log;
    }

    @Counted
    @Interval(0.5f)
    @Writes(Log.class)
    void beat() {
        log.add("Pulse.beat");
    }
}
