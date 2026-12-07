package be.imgn.ecs.tests.modules;

import be.imgn.inject.ConditionalOnProperty;
import be.imgn.inject.Inject;

/// A host present only when its injector, or the system, sets `ecs.tests.beacon` to `on`.
@ConditionalOnProperty(value = "ecs.tests.beacon", havingValue = "on")
public final class Beacon {

    private final Counts counts;

    /// Creates the host.
    ///
    /// @param counts the injector's counts
    @Inject
    public Beacon(Counts counts) {
        this.counts = counts;
    }

    @Stepping
    void flash() {
        counts.add("flashed");
    }
}
