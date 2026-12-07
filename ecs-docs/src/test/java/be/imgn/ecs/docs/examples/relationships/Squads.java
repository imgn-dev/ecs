package be.imgn.ecs.docs.examples.relationships;

import be.imgn.ecs.ChildOf;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Read;
import be.imgn.ecs.RelationStore;
import be.imgn.ecs.With;

public class Squads {
    @Muster
    @With(Leader.class)
    void count(Squad squad, @EntityId long leader, @Read RelationStore<ChildOf> children) {
        int members = 0;
        for (long child = children.firstSource(leader); child != 0L; child = children.nextSource(child)) {
            members++;
        }
        squad.members(members);
    }
}
