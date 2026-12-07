package be.imgn.ecs.docs.examples.relationships;

import be.imgn.ecs.ChildOf;
import be.imgn.ecs.RelationStore;

final class Hierarchy {
    private Hierarchy() {}

    static int descendants(RelationStore<ChildOf> children, long entity) {
        int count = 0;
        for (long child = children.firstSource(entity); child != 0L; child = children.nextSource(child)) {
            count += 1 + descendants(children, child);
        }
        return count;
    }
}
