package be.imgn.ecs.tests.activation;

import be.imgn.ecs.Standalone;
import be.imgn.ecs.Writes;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// A singleton host with systems in both phases of [Switched], one in [Elsewhere] and a standalone one.
@Singleton
public final class Lamp {

    private final Log log;

    /// Creates the host.
    ///
    /// @param log where its systems record
    @Inject
    public Lamp(Log log) {
        this.log = log;
    }

    @PreSwitched
    @Writes(Log.class)
    void warm() {
        log.add("Lamp.warm");
    }

    @Switched
    @Writes(Log.class)
    void shine() {
        log.add("Lamp.shine");
    }

    @Elsewhere
    @Writes(Log.class)
    void glow() {
        log.add("Lamp.glow");
    }

    @Standalone
    void flash() {
        log.add("Lamp.flash");
    }
}
