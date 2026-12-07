package be.imgn.ecs.tests.observers;

import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.OnRemove;
import be.imgn.ecs.Query;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.With;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Trigger;
import be.imgn.ecs.tests.components.Vitality;
import be.imgn.inject.Inject;

/// A host with only observers, named so that its buffers apply before every other observer's:
/// its observers of `Trigger` run the scripts `Alpha.take` and `Alpha.drop`.
public final class Alpha {

    private final Ledger ledger;

    /// Creates the host.
    ///
    /// @param ledger the ledger
    @Inject
    public Alpha(Ledger ledger) {
        this.ledger = ledger;
    }

    @OnAdd(Trigger.class)
    void take(
            @EntityId long entity,
            World world,
            Commands commands,
            Store<Vitality> vitality,
            Store<Trigger> triggers,
            @With(Vitality.class) Query query) {
        ledger.add("Alpha.take " + entity);
        ledger.run("Alpha.take", new Call(entity, world, commands, vitality, triggers, query));
    }

    @OnRemove
    void drop(
            @Read Trigger trigger,
            @EntityId long entity,
            World world,
            Commands commands,
            Store<Vitality> vitality,
            Store<Trigger> triggers,
            @With(Vitality.class) Query query) {
        ledger.add("Alpha.drop " + entity);
        ledger.run("Alpha.drop", new Call(entity, world, commands, vitality, triggers, query));
    }
}
