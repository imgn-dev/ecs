package be.imgn.ecs.tests.modules;

import be.imgn.ecs.Read;
import be.imgn.ecs.Writes;
import be.imgn.ecs.tests.components.Position;
import be.imgn.inject.Inject;

/// Milestone 13's `CameraFollow`: a `Stepping` system a server's host filter leaves out.
public final class Tracker {

    private final Counts counts;

    /// Creates the host, counting the construction.
    ///
    /// @param counts the injector's counts
    @Inject
    public Tracker(Counts counts) {
        this.counts = counts;
        counts.add("tracker");
    }

    @Stepping
    @Writes(Counts.class)
    void track(@Read Position position) {
        counts.add("tracked");
    }
}
