package be.imgn.ecs.tests.observers;

import be.imgn.ecs.Changed;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.Query;
import be.imgn.ecs.Read;
import be.imgn.ecs.Writes;
import be.imgn.ecs.tests.components.Trigger;
import be.imgn.ecs.tests.components.Vitality;
import be.imgn.inject.Inject;

/// Change detection around observers: a system healing on request, a system and an observer seeing the vitality
/// changed since their last run, and an observer querying the vitality changed in its batch's window.
public final class Wards {

    private final Ledger ledger;

    /// Creates the host.
    ///
    /// @param ledger the ledger
    @Inject
    public Wards(Ledger ledger) {
        this.ledger = ledger;
    }

    @Vigil
    @Writes(Ledger.class)
    void heal(Vitality vitality) {
        if (ledger.healing()) {
            vitality.points++;
        }
    }

    @Vigil
    @Changed(Vitality.class)
    @Writes(Ledger.class)
    void seen(@Read Vitality vitality, @EntityId long entity) {
        ledger.add("seen " + entity + " " + vitality.points);
    }

    @OnAdd(Trigger.class)
    @Changed(Vitality.class)
    void noticed(@Read Vitality vitality, @EntityId long entity) {
        ledger.add("noticed " + entity + " " + vitality.points);
    }

    @OnAdd(Trigger.class)
    void surveyed(@Changed(Vitality.class) Query changed) {
        var count = 0;
        try (var cursor = changed.cursor()) {
            while (cursor.next()) {
                count++;
            }
        }
        ledger.add("surveyed " + count);
    }
}
