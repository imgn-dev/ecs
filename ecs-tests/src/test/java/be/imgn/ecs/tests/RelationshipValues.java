package be.imgn.ecs.tests;

import be.imgn.ecs.ChildOf;
import be.imgn.ecs.RelationStore;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.relations.components.Ident;
import be.imgn.ecs.tests.relations.components.LastAttacker;
import be.imgn.ecs.tests.relations.components.Targets;
import be.imgn.ecs.tests.relations.components.Within;
import java.util.ArrayList;
import java.util.List;

/// What the relationship tests share: labelled entities, relationship values and walks.
final class RelationshipValues {

    private RelationshipValues() {}

    /// Creates an entity labelled with an id, so the recording observers see it.
    static long labelled(World world, int id) {
        var entity = world.create();
        var ident = new Ident();
        ident.id = id;
        world.add(entity, ident);
        return entity;
    }

    /// Returns the label of an entity.
    static int label(World world, long entity) {
        var ident = new Ident();
        world.store(Ident.class).read(entity, ident);
        return ident.id;
    }

    /// Returns the labels of entities, in order, each after a prefix.
    static List<String> labels(World world, String prefix, List<Long> entities) {
        return entities.stream().map(entity -> prefix + label(world, entity)).toList();
    }

    static ChildOf childOf(long parent) {
        var value = new ChildOf();
        value.parent = parent;
        return value;
    }

    static Targets targets(long target, float lockedFor) {
        var value = new Targets();
        value.target = target;
        value.lockedFor = lockedFor;
        return value;
    }

    static LastAttacker lastAttacker(long attacker) {
        var value = new LastAttacker();
        value.attacker = attacker;
        return value;
    }

    static Within within(long zone) {
        var value = new Within();
        value.zone = zone;
        return value;
    }

    /// Walks a target's list.
    static List<Long> sources(RelationStore<?> store, long target) {
        var sources = new ArrayList<Long>();
        for (var source = store.firstSource(target); source != 0L; source = store.nextSource(source)) {
            sources.add(source);
        }
        return sources;
    }
}
