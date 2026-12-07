package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Reads;
import be.imgn.inject.Inject;

/// A system of `@Chunks` declaring no access, so it has no edge with the other one of [Earlier] and [Later]; it runs
/// the script [Handoff] holds for it. Earlier comes first in the defined order.
public final class Earlier {

    private final Handoff handoff;

    /// Creates the host.
    ///
    /// @param handoff the scripts
    @Inject
    public Earlier(Handoff handoff) {
        this.handoff = handoff;
    }

    @Chunks
    @Reads({})
    void alpha(Commands commands) {
        handoff.alpha(commands);
    }
}
