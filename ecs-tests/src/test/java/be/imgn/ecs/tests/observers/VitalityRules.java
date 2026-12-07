package be.imgn.ecs.tests.observers;

import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.OnRemove;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.With;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Corpse;
import be.imgn.ecs.tests.components.Hostile;
import be.imgn.ecs.tests.components.Vitality;
import be.imgn.inject.Inject;

/// The milestone's `HealthRules` over `Vitality`: hostile entities gaining vitality have it scaled and written back,
/// and an entity losing it, unless destroyed, becomes a corpse in a further round.
public final class VitalityRules {

    private final Ledger ledger;

    /// Creates the rules.
    ///
    /// @param ledger the ledger, which holds the difficulty factor
    @Inject
    public VitalityRules(Ledger ledger) {
        this.ledger = ledger;
    }

    @OnAdd
    @With(Hostile.class)
    void scale(Vitality vitality, @EntityId long entity) {
        vitality.points = vitality.points * ledger.factor();
        ledger.add("scale " + entity + " " + vitality.points);
    }

    @OnRemove
    void lost(@Read Vitality vitality, @EntityId long entity, World world, Commands commands, Store<Corpse> corpses) {
        var alive = world.isAlive(entity);
        ledger.add("lost " + entity + " " + vitality.points + (alive ? "" : " dead"));
        if (alive) {
            corpses.add(commands, entity);
        }
    }
}
