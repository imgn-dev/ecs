package be.imgn.ecs.tests.observers;

import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Flush;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.OnRemove;
import be.imgn.ecs.Query;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.With;
import be.imgn.ecs.World;
import be.imgn.ecs.Writes;
import be.imgn.ecs.tests.components.Trigger;
import be.imgn.ecs.tests.components.Vitality;
import be.imgn.inject.Inject;

/// Observers and systems that run the scripts a test sets on the ledger, named `Scripted.method`: observers of
/// `Trigger` added and removed, and three systems of `@Vigil` around a flush point.
public final class Scripted {

    private final Ledger ledger;

    /// Creates the host.
    ///
    /// @param ledger the ledger
    @Inject
    public Scripted(Ledger ledger) {
        this.ledger = ledger;
    }

    @OnAdd
    void added(
            @Read Trigger trigger,
            @EntityId long entity,
            World world,
            Commands commands,
            Store<Vitality> vitality,
            Store<Trigger> triggers,
            @With(Vitality.class) Query query) {
        ledger.add("Scripted.added " + trigger.code);
        ledger.run("Scripted.added", new Call(entity, world, commands, vitality, triggers, query));
    }

    @OnRemove
    void removed(
            @Read Trigger trigger,
            @EntityId long entity,
            World world,
            Commands commands,
            Store<Vitality> vitality,
            Store<Trigger> triggers,
            @With(Vitality.class) Query query) {
        ledger.add("Scripted.removed " + trigger.code);
        ledger.run("Scripted.removed", new Call(entity, world, commands, vitality, triggers, query));
    }

    @Vigil
    @Writes(Ledger.class)
    void act(
            World world,
            Commands commands,
            Store<Vitality> vitality,
            Store<Trigger> triggers,
            @With(Vitality.class) Query query) {
        ledger.add("Scripted.act");
        ledger.run("Scripted.act", new Call(0, world, commands, vitality, triggers, query));
    }

    @Vigil
    @Flush
    @Writes(Ledger.class)
    void barrier() {
        ledger.add("Scripted.barrier");
    }

    @Vigil
    @Writes(Ledger.class)
    void late(
            World world,
            Commands commands,
            Store<Vitality> vitality,
            Store<Trigger> triggers,
            @With(Vitality.class) Query query) {
        ledger.add("Scripted.late");
        ledger.run("Scripted.late", new Call(0, world, commands, vitality, triggers, query));
    }
}
