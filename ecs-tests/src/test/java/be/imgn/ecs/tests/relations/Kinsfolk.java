package be.imgn.ecs.tests.relations;

import be.imgn.ecs.Changed;
import be.imgn.ecs.ChildOf;
import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Flush;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.OnDestroy;
import be.imgn.ecs.OnRemove;
import be.imgn.ecs.Read;
import be.imgn.ecs.RelationStore;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.relations.components.Ident;
import be.imgn.ecs.tests.relations.components.LastAttacker;
import be.imgn.ecs.tests.relations.components.Targets;
import be.imgn.ecs.tests.relations.components.Tether;
import be.imgn.inject.Inject;

/// The scripted members of the relationship tests: three `@Lineage` systems running the scripts a test sets, two
/// before a flush point (so two buffers of one flush) and one after it; systems filtering on changed relationships;
/// and observers recording the events policies cause. Every recording member requires an `Ident`, which only the
/// relationship tests' entities carry; `labelled` runs its script on every `ChildOf` added to such an entity.
public final class Kinsfolk {

    private final Kin kin;

    /// Creates the host.
    ///
    /// @param kin the ledger
    @Inject
    public Kinsfolk(Kin kin) {
        this.kin = kin;
    }

    @Lineage
    void opening(
            World world,
            Commands commands,
            RelationStore<ChildOf> parents,
            RelationStore<Targets> targets,
            RelationStore<LastAttacker> attackers) {
        kin.add("opening");
        kin.run("opening", new Call(0, world, commands, parents, targets, attackers));
    }

    @Lineage
    void first(
            World world,
            Commands commands,
            RelationStore<ChildOf> parents,
            RelationStore<Targets> targets,
            RelationStore<LastAttacker> attackers) {
        kin.add("first");
        kin.run("first", new Call(0, world, commands, parents, targets, attackers));
    }

    @Lineage
    @Flush
    void barrier() {
        kin.add("barrier");
    }

    @Lineage
    void second(
            World world,
            Commands commands,
            RelationStore<ChildOf> parents,
            RelationStore<Targets> targets,
            RelationStore<LastAttacker> attackers) {
        kin.add("second");
        kin.run("second", new Call(0, world, commands, parents, targets, attackers));
    }

    @Lineage
    @Changed(ChildOf.class)
    void reparented(@Read ChildOf childOf, @Read Ident ident) {
        kin.add("reparented " + ident.id);
    }

    @Lineage
    @Changed(Targets.class)
    void retargeted(@Read Targets targets, @Read Ident ident) {
        kin.add("retargeted " + ident.id);
    }

    @Lineage
    @Changed(Tether.class)
    void slackened(@Read Tether tether, @Read Ident ident) {
        kin.add("slackened " + ident.id);
    }

    @OnAdd
    void gained(@Read Targets targets, @Read Ident ident) {
        kin.add("gained " + ident.id);
    }

    @OnRemove
    void lost(@Read Targets targets, @Read Ident ident) {
        kin.add("lost " + ident.id);
    }

    @OnRemove
    void orphaned(@Read ChildOf childOf, @Read Ident ident) {
        kin.add("orphaned " + ident.id);
    }

    @OnDestroy
    void destroyed(@Read Ident ident) {
        kin.add("destroyed " + ident.id);
    }

    @OnAdd(ChildOf.class)
    void labelled(
            @Read Ident ident,
            @EntityId long entity,
            World world,
            Commands commands,
            RelationStore<ChildOf> parents,
            RelationStore<Targets> targets,
            RelationStore<LastAttacker> attackers) {
        kin.run("labelled", new Call(entity, world, commands, parents, targets, attackers));
    }
}
