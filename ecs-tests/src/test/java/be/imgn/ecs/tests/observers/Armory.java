package be.imgn.ecs.tests.observers;

import be.imgn.ecs.EntityId;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.OnRemove;
import be.imgn.ecs.Read;
import be.imgn.ecs.tests.components.Armor;
import be.imgn.ecs.tests.components.Exploding;
import be.imgn.ecs.tests.components.Locus;
import be.imgn.inject.Inject;
import org.jspecify.annotations.Nullable;

/// Observers taking a `@Nullable` component, which entities of some tables have and others lack.
public final class Armory {

    private final Ledger ledger;

    /// Creates the host.
    ///
    /// @param ledger the ledger
    @Inject
    public Armory(Ledger ledger) {
        this.ledger = ledger;
    }

    @OnAdd(Exploding.class)
    void braced(@Read Locus locus, @Read @Nullable Armor armor, @EntityId long entity) {
        ledger.add("braced " + entity + " " + (armor == null ? "bare" : armor.rating));
    }

    @OnRemove(Exploding.class)
    void spared(@Read Locus locus, @Read @Nullable Armor armor, @EntityId long entity) {
        ledger.add("spared " + entity + " " + (armor == null ? "bare" : armor.rating));
    }
}
