package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.Reads;
import be.imgn.inject.Inject;

/// A system of `@Faults` declaring no access, so it has no edge with the other one of [Primary] and [Secondary]; it
/// runs the script [Faulting] holds for it.
public final class Primary {

    private final Faulting faulting;

    /// Creates the host.
    ///
    /// @param faulting the scripts
    @Inject
    public Primary(Faulting faulting) {
        this.faulting = faulting;
    }

    @Faults
    @Reads({})
    void first() {
        faulting.first();
    }
}
