package be.imgn.ecs.tests.kinds;

import be.imgn.ecs.After;
import be.imgn.ecs.Commands;
import be.imgn.ecs.Flush;
import be.imgn.ecs.Interval;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.tests.components.Crate;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// Packs a crate per tick through a buffer, ships rarely from an interval flush point, and counts the crates after
/// it: the flush point applies whether or not its system fires.
@Singleton
public final class Batcher {

    private int shipped;
    private int counted;

    @Inject
    public Batcher() {}

    @Batched
    void pack(Commands commands, Store<Crate> crates) {
        crates.add(commands, commands.create());
    }

    @Batched
    @Flush
    @Interval(10f)
    @After(method = "pack")
    void ship() {
        shipped++;
    }

    @Batched
    @After(method = "ship")
    void count(@Read Crate crate) {
        counted++;
    }

    /// Returns the runs of the interval flush system.
    ///
    /// @return the runs
    public int shipped() {
        return shipped;
    }

    /// Returns the crates counted after the flush point, over every tick so far.
    ///
    /// @return the count
    public int counted() {
        return counted;
    }
}
