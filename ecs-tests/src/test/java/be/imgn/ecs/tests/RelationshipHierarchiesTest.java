package be.imgn.ecs.tests;

import static be.imgn.ecs.tests.RelationshipValues.childOf;
import static be.imgn.ecs.tests.RelationshipValues.labelled;
import static be.imgn.ecs.tests.RelationshipValues.lastAttacker;
import static be.imgn.ecs.tests.RelationshipValues.sources;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.ChildOf;
import be.imgn.ecs.Engine;
import be.imgn.ecs.RelationStore;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.relations.Kin;
import be.imgn.ecs.tests.relations.Layout;
import be.imgn.ecs.tests.relations.Lineage;
import be.imgn.ecs.tests.relations.Muster;
import be.imgn.ecs.tests.relations.components.Global;
import be.imgn.ecs.tests.relations.components.Holder;
import be.imgn.ecs.tests.relations.components.LastAttacker;
import be.imgn.ecs.tests.relations.components.Leader;
import be.imgn.ecs.tests.relations.components.Local;
import be.imgn.ecs.tests.relations.components.Owner;
import be.imgn.ecs.tests.relations.components.Targets;
import be.imgn.inject.Injector;
import java.util.ArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// Hierarchies: created in one buffer and across the buffers of one flush with provisional handles, references
/// remapped, a stale provisional handle rejected at recording, nested and recursive walks, the walks' argument
/// checks, and the guards of `world.relationStore`.
class RelationshipHierarchiesTest {

    private final Injector injector = Injectors.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();
    private final Kin kin = injector.getInstance(Kin.class);
    private final SystemGroup lineage = engine.systems(Lineage.class);
    private final RelationStore<ChildOf> parents = world.relationStore(ChildOf.class);

    @AfterEach
    void close() {
        injector.close();
    }

    private long entity(int id) {
        return labelled(world, id);
    }

    @Test
    void aSquadIsCreatedInOneBufferWithProvisionalParentsAndReferences() {
        engine.systems(Muster.class).tick(10);

        var leaders = world.query(Aspect.with(Leader.class));
        assertThat(leaders.count()).isOne();
        long leader;
        try (var cursor = leaders.cursor()) {
            assertThat(cursor.next()).isTrue();
            leader = cursor.entity();
        }
        var members = sources(parents, leader);
        assertThat(members).hasSize(4).allMatch(world::isAlive);
        for (var member : members) {
            var value = new ChildOf();
            parents.read(member, value);
            assertThat(value.parent).isEqualTo(leader);
        }
        long banner;
        try (var cursor = world.query(Aspect.with(Owner.class)).cursor()) {
            assertThat(cursor.next()).isTrue();
            banner = cursor.entity();
        }
        var owner = new Owner();
        world.store(Owner.class).read(banner, owner);
        assertThat(owner.owner).isEqualTo(leader);
        var holder = world.newValue(Holder.class);
        world.store(Holder.class).read(banner, holder);
        assertThat(holder.holder()).isEqualTo(leader);
    }

    @Test
    void aHierarchySpansTheBuffersOfOneFlushAndIsWalkedAfterItsFlushPoint() {
        var counts = new ArrayList<Integer>();
        var clan = world.create();
        kin.script("opening", call -> {
            var chief = call.commands().create();
            kin.keep(chief);
            call.parents().add(call.commands(), chief, childOf(clan));
        });
        kin.script("first", call -> {
            for (var i = 0; i < 3; i++) {
                call.parents().add(call.commands(), call.commands().create(), childOf(kin.kept()));
            }
        });
        kin.script("second", call -> {
            // The chief's real handle, from its own parent's list, then a walk of its children.
            var chief = call.parents().firstSource(clan);
            counts.add(sources(call.parents(), chief).size());
            counts.add(sources(call.parents(), clan).size());
        });

        lineage.tick(1);

        assertThat(counts).containsExactly(3, 1);
    }

    @Test
    void aProvisionalHandleKeptFromAnEarlierTickIsRejectedAtRecording() {
        var root = entity(9);
        kin.script("second", call -> kin.keep(call.commands().create()));
        lineage.tick(1);
        var stale = kin.kept();
        var count = world.entityCount();
        kin.script(
                "first",
                call -> call.parents().add(call.commands(), call.commands().create(), childOf(root)));
        kin.script("second", call -> {
            var attacked = call.commands().create();
            assertThat(attacked).isNotEqualTo(stale);
            call.attackers().add(call.commands(), attacked, lastAttacker(stale));
        });

        assertThatThrownBy(() -> lineage.tick(1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is stale");

        // What the flush point applied stays; the failing buffer is discarded, its creation with it.
        assertThat(sources(parents, root)).hasSize(1);
        assertThat(world.entityCount()).isEqualTo(count + 1);
        assertThat(world.query(Aspect.with(LastAttacker.class)).count()).isZero();
        kin.unscript();
        lineage.tick(1);
        assertThat(world.entityCount()).isEqualTo(count + 1);
    }

    @Test
    void provisionalHandlesAreRejectedOutsideBuffers() {
        var entity = entity(1);
        kin.script("first", call -> {
            var provisional = call.commands().create();
            kin.keep(provisional);
            call.parents().firstSource(provisional);
        });

        assertThatThrownBy(() -> lineage.tick(1)).isInstanceOf(IllegalArgumentException.class);
        var provisional = kin.kept();
        var owner = new Owner();
        owner.owner = provisional;
        assertThatThrownBy(() -> world.add(entity, owner)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> world.store(Owner.class).add(entity, owner))
                .isInstanceOf(IllegalArgumentException.class);
        var holder = world.newValue(Holder.class);
        holder.holder(provisional);
        assertThatThrownBy(() -> world.add(entity, holder)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> world.add(entity, childOf(provisional))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> parents.firstSource(provisional)).isInstanceOf(IllegalArgumentException.class);
        assertThat(world.has(entity, Owner.class)).isFalse();
        assertThat(world.has(entity, Holder.class)).isFalse();
    }

    @Test
    void hierarchiesAreWalkedRecursivelyAndInNestedWalks() {
        var root = node(1, 1);
        var a = node(2, 0);
        var b = node(0, 3);
        var leaf = node(1, 1);
        world.add(a, childOf(root));
        world.add(b, childOf(root));
        world.add(leaf, childOf(a));

        engine.systems(Layout.class).tick(1);

        assertThat(global(root)).containsExactly(1f, 1f);
        assertThat(global(a)).containsExactly(3f, 1f);
        assertThat(global(b)).containsExactly(1f, 4f);
        assertThat(global(leaf)).containsExactly(4f, 2f);
        var pairs = new ArrayList<String>();
        for (var child = parents.firstSource(root); child != 0L; child = parents.nextSource(child)) {
            for (var grandchild = parents.firstSource(child);
                    grandchild != 0L;
                    grandchild = parents.nextSource(grandchild)) {
                pairs.add(child + ">" + grandchild);
            }
            pairs.add(Long.toString(child));
        }
        assertThat(pairs).containsExactlyInAnyOrder(a + ">" + leaf, Long.toString(a), Long.toString(b));
    }

    @Test
    void nextSourceOfAStaleOrUnlinkedSourceThrows() {
        var parent = entity(9);
        var child = entity(1);
        world.add(child, childOf(parent));
        var loner = entity(2);
        world.destroy(child);

        assertThatThrownBy(() -> parents.nextSource(child)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> parents.nextSource(loner)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> parents.nextSource(parent)).isInstanceOf(IllegalArgumentException.class);
        assertThat(parents.firstSource(parent)).isZero();
    }

    @Test
    void worldRelationStoreIsTheWorldStoreAndIsGuarded() {
        assertThat(world.relationStore(ChildOf.class)).isSameAs(world.store(ChildOf.class));
        assertThat(world.relationStore(Targets.class)).isSameAs(world.store(Targets.class));
        assertThatThrownBy(() -> world.relationStore(Owner.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is not a @Relation");

        kin.script("first", call -> call.world().relationStore(ChildOf.class));
        assertThatThrownBy(() -> lineage.tick(1)).isInstanceOf(IllegalStateException.class);
        kin.unscript();

        var parent = entity(9);
        var child = entity(1);
        kin.script("labelled", call -> call.world().relationStore(ChildOf.class));
        assertThatThrownBy(() -> world.add(child, childOf(parent))).isInstanceOf(IllegalStateException.class);
        // The add stands: the observer ran after it, in its round. A first add during a tick runs it at the flush.
        assertThat(world.has(child, ChildOf.class)).isTrue();
        var other = entity(2);
        kin.script("first", call -> call.parents().add(call.commands(), other, childOf(parent)));
        assertThatThrownBy(() -> lineage.tick(1)).isInstanceOf(IllegalStateException.class);
    }

    private long node(float x, float y) {
        var entity = world.create();
        var local = new Local();
        local.x = x;
        local.y = y;
        world.add(entity, local);
        world.add(entity, new Global());
        return entity;
    }

    private float[] global(long entity) {
        var value = new Global();
        world.store(Global.class).read(entity, value);
        return new float[] {value.x, value.y};
    }
}
