package be.imgn.ecs.tests.observers;

import be.imgn.ecs.Added;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.Read;
import be.imgn.ecs.tests.components.Armor;
import be.imgn.ecs.tests.components.Vitality;
import be.imgn.inject.Inject;

/// Observers that throw at the entity the ledger names: one writing vitality when armor is added, one filtered on
/// vitality added since its last batch, which records only while a failure is armed.
public final class Failing {

    private final Ledger ledger;

    /// Creates the host.
    ///
    /// @param ledger the ledger
    @Inject
    public Failing(Ledger ledger) {
        this.ledger = ledger;
    }

    @OnAdd(Armor.class)
    void harden(Vitality vitality, @EntityId long entity) {
        if (entity == ledger.failAt()) {
            throw new IllegalStateException("harden failed at " + entity);
        }
        vitality.points += 100;
        ledger.add("harden " + entity);
    }

    @OnAdd
    @Added(Vitality.class)
    void vetted(@Read Vitality vitality, @EntityId long entity) {
        if (ledger.failAt() == 0) {
            return;
        }
        ledger.add("vetted " + entity);
        if (entity == ledger.failAt()) {
            throw new IllegalStateException("vetted failed at " + entity);
        }
    }
}
