package be.imgn.ecs.tests.relations;

import be.imgn.ecs.ChildOf;
import be.imgn.ecs.Commands;
import be.imgn.ecs.Interval;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.relations.components.Holder;
import be.imgn.ecs.tests.relations.components.Leader;
import be.imgn.ecs.tests.relations.components.Owner;
import be.imgn.inject.Inject;

/// The milestone's squads, in a group of their own: a hierarchy created in one buffer, with provisional handles as
/// values of a relationship, of a plain field reference and of an accessor reference.
public final class Squads {

    private final ChildOf childOf = new ChildOf();
    private final Owner owner = new Owner();
    private final Holder holder;

    /// Creates the host.
    ///
    /// @param world the world, for the accessor value
    @Inject
    public Squads(World world) {
        holder = world.newValue(Holder.class);
    }

    @Muster
    @Interval(10f)
    void spawnSquad(
            Commands commands,
            Store<ChildOf> parents,
            Store<Leader> leaders,
            Store<Owner> owners,
            Store<Holder> holders) {
        long leader = commands.create();
        leaders.add(commands, leader);
        long banner = commands.create();
        // Provisional in a plain @EntityRef field and in an @EntityRef accessor.
        owner.owner = leader;
        owners.add(commands, banner, owner);
        holder.holder(leader);
        holders.add(commands, banner, holder);
        for (int i = 0; i < 4; i++) {
            long member = commands.create();
            // Provisional: remapped at the flush.
            childOf.parent = leader;
            parents.add(commands, member, childOf);
        }
    }
}
