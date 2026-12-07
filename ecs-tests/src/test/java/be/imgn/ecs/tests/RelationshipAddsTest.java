package be.imgn.ecs.tests;

import static be.imgn.ecs.tests.RelationshipValues.childOf;
import static be.imgn.ecs.tests.RelationshipValues.label;
import static be.imgn.ecs.tests.RelationshipValues.labelled;
import static be.imgn.ecs.tests.RelationshipValues.lastAttacker;
import static be.imgn.ecs.tests.RelationshipValues.sources;
import static be.imgn.ecs.tests.RelationshipValues.targets;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.ChildOf;
import be.imgn.ecs.Engine;
import be.imgn.ecs.RelationStore;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.relations.Kin;
import be.imgn.ecs.tests.relations.Lineage;
import be.imgn.ecs.tests.relations.Rewrite;
import be.imgn.ecs.tests.relations.components.Clasp;
import be.imgn.ecs.tests.relations.components.Ident;
import be.imgn.ecs.tests.relations.components.LastAttacker;
import be.imgn.ecs.tests.relations.components.Targets;
import be.imgn.ecs.tests.relations.components.Tether;
import be.imgn.inject.Injector;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// Adding relationships: a dead target between ticks and at a flush, value-less adds, recording into a buffer whose
/// owner is not running, adds carrying their target, re-targeting and its events and stamps, and writes that leave
/// the target as it is.
class RelationshipAddsTest {

    private final Injector injector = Injectors.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();
    private final Kin kin = injector.getInstance(Kin.class);
    private final SystemGroup lineage = engine.systems(Lineage.class);
    private final RelationStore<ChildOf> parents = world.relationStore(ChildOf.class);
    private final RelationStore<Targets> targets = world.relationStore(Targets.class);
    private final RelationStore<LastAttacker> attackers = world.relationStore(LastAttacker.class);

    @AfterEach
    void close() {
        injector.close();
    }

    private long entity(int id) {
        return labelled(world, id);
    }

    private int id(long entity) {
        return label(world, entity);
    }

    // Every labelled entity in cursor order: tables in order, then rows, so an entity that left its table or row shows.
    private List<Long> layout() {
        var entities = new ArrayList<Long>();
        try (var cursor = world.query(Aspect.with(Ident.class)).cursor()) {
            while (cursor.next()) {
                entities.add(cursor.entity());
            }
        }
        return entities;
    }

    @Test
    void addingWithADeadTargetBetweenTicksThrowsAndLeavesTheWorldAsItWas() {
        var dead = world.create();
        world.destroy(dead);
        var live = entity(9);
        var fresh = entity(1);
        // After fresh in its table, so fresh leaving its row and coming back shows in the layout.
        entity(3);
        var retargeted = entity(2);
        world.add(retargeted, targets(live, 3));
        var entities = world.entityCount();
        var layout = layout();
        kin.clear();

        assertThatThrownBy(() -> world.add(fresh, targets(dead, 1))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> world.store(Targets.class).add(fresh, targets(dead, 1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> world.add(fresh, targets(0L, 1))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> world.add(fresh, childOf(dead))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> world.store(ChildOf.class).add(fresh, childOf(dead)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> world.add(retargeted, targets(dead, 5))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> world.store(Targets.class).add(retargeted, targets(dead, 5)))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(world.has(fresh, Targets.class)).isFalse();
        assertThat(world.has(fresh, ChildOf.class)).isFalse();
        assertThat(id(fresh)).isEqualTo(1);
        var value = read(retargeted);
        assertThat(value.target).isEqualTo(live);
        assertThat(value.lockedFor).isEqualTo(3);
        assertThat(sources(targets, live)).containsExactly(retargeted);
        assertThat(world.entityCount()).isEqualTo(entities);
        assertThat(layout()).isEqualTo(layout);
        assertThat(kin.entries("gained ")).isEmpty();
        assertThat(kin.entries("lost ")).isEmpty();
    }

    @Test
    void atAFlushEachPolicyAppliesToANewRelationshipWithADeadTarget() {
        var target = entity(9);
        var hunter = entity(1);
        var victim = entity(2);
        var child = entity(3);
        kin.script("first", call -> {
            call.commands().destroy(target);
            call.targets().add(call.commands(), hunter, targets(target, 1));
            call.attackers().add(call.commands(), victim, lastAttacker(target));
            call.parents().add(call.commands(), child, childOf(target));
        });
        kin.clear();

        lineage.tick(1);

        assertThat(world.isAlive(target)).isFalse();
        assertThat(world.has(hunter, Targets.class)).isFalse();
        assertThat(kin.entries("gained ")).isEmpty();
        assertThat(attackerOf(victim)).isEqualTo(target);
        assertThatThrownBy(() -> attackers.nextSource(victim)).isInstanceOf(IllegalArgumentException.class);
        assertThat(world.isAlive(child)).isFalse();
    }

    @Test
    void atAFlushEachPolicyAppliesToARetargetingAddWithADeadTarget() {
        var old = entity(8);
        var target = entity(9);
        var hunter = entity(1);
        world.add(hunter, targets(old, 1));
        var victim = entity(2);
        world.add(victim, lastAttacker(old));
        var child = entity(3);
        world.add(child, childOf(old));
        kin.script("first", call -> {
            call.commands().destroy(target);
            call.targets().add(call.commands(), hunter, targets(target, 2));
            call.attackers().add(call.commands(), victim, lastAttacker(target));
            call.parents().add(call.commands(), child, childOf(target));
        });
        kin.clear();

        lineage.tick(1);

        assertThat(world.has(hunter, Targets.class)).isFalse();
        assertThat(kin.entries("lost ")).containsExactly("lost 1");
        assertThat(sources(targets, old)).isEmpty();
        assertThat(attackerOf(victim)).isEqualTo(target);
        assertThat(sources(attackers, old)).isEmpty();
        assertThatThrownBy(() -> attackers.nextSource(victim)).isInstanceOf(IllegalArgumentException.class);
        assertThat(world.isAlive(child)).isFalse();
        assertThat(sources(parents, old)).isEmpty();
    }

    @Test
    void aValueLessAddOfARelationshipThrows() {
        var entity = entity(1);
        kin.script("first", call -> call.parents().add(call.commands(), entity));

        assertThatThrownBy(() -> lineage.tick(1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("A relationship is added with a value");
        assertThatThrownBy(() -> world.store(ChildOf.class).add(entity)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> world.add(entity, ChildOf.class)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> world.add(entity, Targets.class)).isInstanceOf(IllegalArgumentException.class);
        assertThat(world.has(entity, ChildOf.class)).isFalse();
    }

    @Test
    void recordingIntoABufferWhoseOwnerIsNotRunningThrowsBeforeTheReferenceCheck() {
        var parent = entity(9);
        var child = entity(1);
        kin.script("second", call -> {
            kin.keepCall(call);
            kin.keep(call.commands().create());
        });
        lineage.tick(1);
        kin.unscript();
        var kept = kin.keptCall();

        // The kept handle is stale now: the state check comes first.
        assertThatThrownBy(() -> kept.parents().add(kept.commands(), child, childOf(kin.kept())))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> kept.parents().add(kept.commands(), child, childOf(parent)))
                .isInstanceOf(IllegalStateException.class);
        lineage.tick(1);

        assertThat(world.has(child, ChildOf.class)).isFalse();
        assertThat(sources(parents, parent)).isEmpty();
    }

    @Test
    void addsCarryTheTarget() {
        var parent = entity(9);
        var recorded = entity(1);
        var stored = entity(2);
        var added = entity(3);
        kin.script("first", call -> call.parents().add(call.commands(), recorded, childOf(parent)));

        lineage.tick(1);
        world.store(ChildOf.class).add(stored, childOf(parent));
        world.add(added, childOf(parent));

        assertThat(sources(parents, parent)).containsExactlyInAnyOrder(recorded, stored, added);
        for (var child : sources(parents, parent)) {
            var value = new ChildOf();
            world.store(ChildOf.class).read(child, value);
            assertThat(value.parent).isEqualTo(parent);
        }
    }

    @Test
    void retargetingRaisesNoOnAddWhileTheFirstAddDoes() {
        var first = entity(7);
        var second = entity(8);
        var third = entity(9);
        var hunter = entity(1);
        kin.clear();

        world.add(hunter, targets(first, 1));
        world.add(hunter, targets(second, 1));
        kin.script("first", call -> call.targets().add(call.commands(), hunter, targets(third, 1)));
        lineage.tick(1);

        assertThat(kin.entries("gained ")).containsExactly("gained 1");
        assertThat(sources(targets, first)).isEmpty();
        assertThat(sources(targets, second)).isEmpty();
        assertThat(sources(targets, third)).containsExactly(hunter);
        assertThat(read(hunter).target).isEqualTo(third);
    }

    @Test
    void anAddWithAnUnchangedTargetKeepsTheWalkOrderAndStampsChanged() {
        var prey = entity(9);
        var first = entity(1);
        var second = entity(2);
        var third = entity(3);
        world.add(first, targets(prey, 1));
        world.add(second, targets(prey, 2));
        world.add(third, targets(prey, 3));
        lineage.tick(1);
        var order = sources(targets, prey);
        kin.clear();

        world.add(second, targets(prey, 7));
        lineage.tick(1);

        assertThat(sources(targets, prey)).isEqualTo(order);
        assertThat(read(second).lockedFor).isEqualTo(7);
        assertThat(kin.entries("retargeted ")).containsExactly("retargeted 2");
    }

    @Test
    void reTargetingIsSeenByAChangedFilter() {
        var first = entity(8);
        var second = entity(9);
        var child = entity(1);
        world.add(child, childOf(first));
        lineage.tick(1);
        lineage.tick(1);
        kin.clear();

        world.add(child, childOf(second));
        lineage.tick(1);

        assertThat(kin.entries("reparented ")).containsExactly("reparented 1");
        assertThat(sources(parents, second)).containsExactly(child);
        assertThat(sources(parents, first)).isEmpty();
    }

    @Test
    void writesLeaveTheTargetAndWriteTheOtherMembers() {
        var anchor = entity(9);
        var other = entity(8);
        var hunter = entity(1);
        world.add(hunter, targets(anchor, 1));
        var tethered = entity(2);
        var tether = world.newValue(Tether.class);
        tether.anchor = anchor;
        tether.length = 1;
        tether.slack(1);
        world.add(tethered, tether);
        var clasped = entity(3);
        var clasp = world.newValue(Clasp.class);
        clasp.hook = anchor;
        clasp.strength = 1;
        clasp.grip(1);
        world.add(clasped, clasp);
        lineage.tick(1);
        kin.clear();

        // Write-backs: field members stored back, accessor members written in place, the target left as it is.
        engine.systems(Rewrite.class).tick(1);
        lineage.tick(1);

        assertThat(read(hunter).target).isEqualTo(anchor);
        assertThat(read(hunter).lockedFor).isEqualTo(2);
        world.store(Tether.class).read(tethered, tether);
        assertThat(tether.anchor).isEqualTo(anchor);
        assertThat(tether.length).isEqualTo(2);
        assertThat(tether.slack()).isEqualTo(2);
        world.store(Clasp.class).read(clasped, clasp);
        assertThat(clasp.hook).isEqualTo(anchor);
        assertThat(clasp.strength).isEqualTo(2);
        assertThat(clasp.grip()).isEqualTo(2);
        // Targets and Tether are tracked, so their writes are seen as changes.
        assertThat(kin.entries("retargeted ")).containsExactly("retargeted 1");
        assertThat(kin.entries("slackened ")).containsExactly("slackened 2");

        // Store.write: the other members written, the target left as it is.
        world.store(Targets.class).write(hunter, targets(other, 5));
        tether.anchor = other;
        tether.length = 5;
        tether.slack(5);
        world.store(Tether.class).write(tethered, tether);
        clasp.hook = other;
        clasp.strength = 5;
        clasp.grip(5);
        world.store(Clasp.class).write(clasped, clasp);

        assertThat(read(hunter).target).isEqualTo(anchor);
        assertThat(read(hunter).lockedFor).isEqualTo(5);
        world.store(Tether.class).read(tethered, tether);
        assertThat(tether.anchor).isEqualTo(anchor);
        assertThat(tether.length).isEqualTo(5);
        assertThat(tether.slack()).isEqualTo(5);
        world.store(Clasp.class).read(clasped, clasp);
        assertThat(clasp.hook).isEqualTo(anchor);
        assertThat(clasp.strength).isEqualTo(5);
        assertThat(clasp.grip()).isEqualTo(5);
        assertThat(sources(targets, anchor)).containsExactly(hunter);
        assertThat(sources(world.relationStore(Tether.class), anchor)).containsExactly(tethered);
        assertThat(sources(world.relationStore(Clasp.class), anchor)).containsExactly(clasped);
        assertThat(sources(targets, other)).isEmpty();
        assertThat(id(hunter)).isEqualTo(1);
    }

    private Targets read(long hunter) {
        var value = new Targets();
        world.store(Targets.class).read(hunter, value);
        return value;
    }

    private long attackerOf(long victim) {
        var value = new LastAttacker();
        world.store(LastAttacker.class).read(victim, value);
        return value.attacker;
    }
}
