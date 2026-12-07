package be.imgn.ecs.tests.activation;

import be.imgn.ecs.Standalone;
import be.imgn.ecs.Writes;
import be.imgn.inject.Inject;

/// An unscoped host, open to a subclass bound in its place: its systems share the one instance their contribution
/// got.
public class Beacon {

    private final Log log;

    /// Creates the host.
    ///
    /// @param log where its systems record
    @Inject
    public Beacon(Log log) {
        this.log = log;
    }

    @Elsewhere
    @Writes(Log.class)
    void blink() {
        log.add("Beacon.blink");
    }

    @Standalone
    void pulse() {
        log.add("Beacon.pulse");
    }
}
