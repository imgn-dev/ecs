package be.imgn.ecs.tests.observers;

import be.imgn.ecs.EntityId;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.OnCreate;
import be.imgn.ecs.OnDestroy;
import be.imgn.ecs.Read;
import be.imgn.ecs.tests.components.Corpse;
import be.imgn.ecs.tests.components.Hostile;
import be.imgn.ecs.tests.components.Locus;
import be.imgn.inject.Inject;

/// The milestone's `Bookkeeping` over `Locus`: destructions and creations of placed entities, hostile entities
/// enlisted by a tag observed by name, and corpses counted.
public final class Bookkeeping {

    private final Ledger ledger;

    /// Creates the bookkeeping.
    ///
    /// @param ledger the ledger
    @Inject
    public Bookkeeping(Ledger ledger) {
        this.ledger = ledger;
    }

    @OnDestroy
    void died(@Read Locus locus, @EntityId long entity) {
        ledger.add("died " + entity + " " + locus.x() + "," + locus.y());
    }

    @OnCreate
    void created(@Read Locus locus, @EntityId long entity) {
        ledger.add("created " + entity + " " + locus.x());
    }

    @OnAdd(Hostile.class)
    void enlisted(@EntityId long entity) {
        ledger.add("enlisted " + entity);
    }

    @OnAdd(Corpse.class)
    void buried(@EntityId long entity) {
        ledger.add("corpse " + entity);
    }
}
