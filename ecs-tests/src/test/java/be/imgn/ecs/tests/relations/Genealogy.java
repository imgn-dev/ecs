package be.imgn.ecs.tests.relations;

import be.imgn.ecs.ChildOf;
import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.OnDestroy;
import be.imgn.ecs.OnRemove;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.With;
import be.imgn.ecs.tests.relations.components.Leader;
import be.imgn.ecs.tests.relations.components.Targets;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The relationship allocation workload: every tick a system disbands the last squad, whose destruction cascades to
/// its members and removes its hunter's prey, and another musters a new one in one buffer, with provisional parents
/// and prey; observers count the events the policies cause.
@Singleton
public final class Genealogy {

    /// The members of a squad, its hunter excluded.
    public static final int MEMBERS = 3;

    private final ChildOf childOf = new ChildOf();
    private final Targets targets = new Targets();
    private int lost;
    private int fallen;

    /// Creates the host.
    @Inject
    public Genealogy() {}

    @Kindred
    @With(Leader.class)
    void disband(@EntityId long leader, Commands commands) {
        commands.destroy(leader);
    }

    @Kindred
    void muster(Commands commands, Store<Leader> leaders, Store<ChildOf> parents, Store<Targets> prey) {
        long leader = commands.create();
        leaders.add(commands, leader);
        childOf.parent = leader;
        for (int i = 0; i < MEMBERS; i++) {
            parents.add(commands, commands.create(), childOf);
        }
        long hunter = commands.create();
        parents.add(commands, hunter, childOf);
        targets.target = leader;
        prey.add(commands, hunter, targets);
    }

    @OnRemove
    void lostPrey(@Read Targets targets) {
        lost++;
    }

    @OnDestroy
    @With(Leader.class)
    void fell(@EntityId long leader) {
        fallen++;
    }

    /// Returns how many `Targets` were removed.
    ///
    /// @return the count
    public int lost() {
        return lost;
    }

    /// Returns how many leaders were destroyed.
    ///
    /// @return the count
    public int fallen() {
        return fallen;
    }
}
