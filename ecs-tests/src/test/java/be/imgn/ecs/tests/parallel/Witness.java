package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Reads;
import be.imgn.inject.Inject;

/// A system of `@Faults` creating an entity each tick once [Faulting] says so. It comes after every other system of
/// the group in the defined order, after its `@Flush`, so a failed tick discards what it recorded.
public final class Witness {

    private final Faulting faulting;

    /// Creates the host.
    ///
    /// @param faulting the switch
    @Inject
    public Witness(Faulting faulting) {
        this.faulting = faulting;
    }

    @Faults
    @Reads({})
    void create(Commands commands) {
        if (faulting.creating()) {
            commands.create();
        }
    }
}
