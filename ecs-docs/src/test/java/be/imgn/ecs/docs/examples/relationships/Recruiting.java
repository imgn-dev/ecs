package be.imgn.ecs.docs.examples.relationships;

import be.imgn.ecs.ChildOf;
import be.imgn.ecs.Commands;
import be.imgn.ecs.Flush;
import be.imgn.ecs.RelationStore;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.inject.Inject;

public class Recruiting {
    private final ChildOf childOf = new ChildOf();
    private final Squad squad;
    private boolean recruited;

    @Inject
    public Recruiting(World world) {
        squad = world.newValue(Squad.class);
    }

    @Muster
    @Flush
    void recruit(Commands commands, Store<Leader> leaders, Store<Squad> squads, RelationStore<ChildOf> children) {
        if (recruited) {
            return;
        }
        recruited = true;
        long leader = commands.create();
        leaders.add(commands, leader);
        squads.add(commands, leader, squad);
        childOf.parent = leader;
        for (int i = 0; i < 3; i++) {
            children.add(commands, commands.create(), childOf);
        }
    }
}
