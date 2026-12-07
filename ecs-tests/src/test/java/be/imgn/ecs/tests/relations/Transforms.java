package be.imgn.ecs.tests.relations;

import be.imgn.ecs.ChildOf;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Read;
import be.imgn.ecs.RelationStore;
import be.imgn.ecs.Store;
import be.imgn.ecs.Without;
import be.imgn.ecs.tests.relations.components.Global;
import be.imgn.ecs.tests.relations.components.Local;

/// The milestone's transforms, in a group of their own: each root's hierarchy walked recursively, every node's world
/// position written from its parent's and its own offset.
public final class Transforms {

    private final Local local = new Local();
    private final Global global = new Global();

    @Layout
    @Without(ChildOf.class)
    void propagate(
            @Read Local root,
            @EntityId long entity,
            @Read RelationStore<ChildOf> children,
            @Read Store<Local> locals,
            Store<Global> globals) {
        visit(entity, root.x, root.y, children, locals, globals);
    }

    private void visit(
            long node, float x, float y, RelationStore<ChildOf> children, Store<Local> locals, Store<Global> globals) {
        global.x = x;
        global.y = y;
        globals.write(node, global);
        for (long child = children.firstSource(node); child != 0L; child = children.nextSource(child)) {
            locals.read(child, local);
            visit(child, x + local.x, y + local.y, children, locals, globals);
        }
    }
}
