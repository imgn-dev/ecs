package be.imgn.ecs.tests;

import static be.imgn.ecs.tests.RelationshipValues.childOf;
import static be.imgn.ecs.tests.RelationshipValues.labelled;
import static be.imgn.ecs.tests.RelationshipValues.labels;
import static be.imgn.ecs.tests.RelationshipValues.lastAttacker;
import static be.imgn.ecs.tests.RelationshipValues.sources;
import static be.imgn.ecs.tests.RelationshipValues.targets;
import static be.imgn.ecs.tests.RelationshipValues.within;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.ChildOf;
import be.imgn.ecs.Engine;
import be.imgn.ecs.RelationStore;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.relations.Kin;
import be.imgn.ecs.tests.relations.Lineage;
import be.imgn.ecs.tests.relations.components.LastAttacker;
import be.imgn.ecs.tests.relations.components.Targets;
import be.imgn.ecs.tests.relations.components.Within;
import be.imgn.inject.Injector;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// What destroying a target does to its sources: each policy between ticks and at a flush, cascades over several
/// levels, the order the policies apply in as observers see it, recycled indices and self-references.
class RelationshipPoliciesTest {

    private final Injector injector = Injectors.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();
    private final Kin kin = injector.getInstance(Kin.class);
    private final SystemGroup lineage = engine.systems(Lineage.class);
    private final RelationStore<ChildOf> parents = world.relationStore(ChildOf.class);
    private final RelationStore<Targets> targets = world.relationStore(Targets.class);
    private final RelationStore<LastAttacker> attackers = world.relationStore(LastAttacker.class);
    private final RelationStore<Within> zones = world.relationStore(Within.class);

    @AfterEach
    void close() {
        injector.close();
    }

    private long entity(int id) {
        return labelled(world, id);
    }

    private List<String> ids(String prefix, List<Long> entities) {
        return labels(world, prefix, entities);
    }

    @Test
    void removeTakesTheRelationshipFromEverySourceInListOrder() {
        var prey = entity(1);
        var first = entity(2);
        var second = entity(3);
        world.add(first, targets(prey, 1));
        world.add(second, targets(prey, 2));
        var lost = ids("lost ", sources(targets, prey));
        kin.clear();

        world.destroy(prey);

        assertThat(world.isAlive(first)).isTrue();
        assertThat(world.isAlive(second)).isTrue();
        assertThat(world.has(first, Targets.class)).isFalse();
        assertThat(world.has(second, Targets.class)).isFalse();
        assertThat(kin.entries("lost ")).containsExactlyElementsOf(lost).hasSize(2);
        assertThat(kin.entries("destroyed ")).containsExactly("destroyed 1");
    }

    @Test
    void destroySourceCascadesOverSeveralLevelsBreadthFirst() {
        var root = entity(1);
        var a = entity(2);
        var b = entity(3);
        world.add(a, childOf(root));
        world.add(b, childOf(root));
        var a1 = entity(4);
        var a2 = entity(5);
        world.add(a1, childOf(a));
        world.add(a2, childOf(a));
        var b1 = entity(6);
        world.add(b1, childOf(b));
        var deep = entity(7);
        world.add(deep, childOf(a1));
        var bystander = entity(8);
        var order = breadthFirst(root, List.of(parents));
        var destroyed = ids("destroyed ", order);
        var orphaned = ids("orphaned ", order.subList(1, order.size()));
        var count = world.entityCount();
        kin.clear();

        world.destroy(root);

        assertThat(order).hasSize(7);
        assertThat(order).allMatch(entity -> !world.isAlive(entity));
        assertThat(world.isAlive(bystander)).isTrue();
        assertThat(world.entityCount()).isEqualTo(count - 7);
        assertThat(kin.entries("destroyed ")).containsExactlyElementsOf(destroyed);
        assertThat(kin.entries("orphaned ")).containsExactlyElementsOf(orphaned);
    }

    @Test
    void noneKeepsTheDeadTargetsHandleAndUnlinksTheList() {
        var attacker = entity(1);
        var first = entity(2);
        var second = entity(3);
        world.add(first, lastAttacker(attacker));
        world.add(second, lastAttacker(attacker));
        kin.clear();

        world.destroy(attacker);

        for (var victim : List.of(first, second)) {
            assertThat(world.isAlive(victim)).isTrue();
            assertThat(world.has(victim, LastAttacker.class)).isTrue();
            assertThat(attackerOf(victim)).isEqualTo(attacker);
            assertThatThrownBy(() -> attackers.nextSource(victim))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("is not linked");
        }
        assertThat(world.isAlive(attacker)).isFalse();
        assertThat(attackers.firstSource(attacker)).isZero();
        assertThat(kin.entries("destroyed ")).containsExactly("destroyed 1");
    }

    @Test
    void thePoliciesApplyAtAFlushAndTheirEventsRunInItsRound() {
        var prey = entity(1);
        var hunter = entity(2);
        world.add(hunter, targets(prey, 1));
        var root = entity(3);
        var child = entity(4);
        world.add(child, childOf(root));
        var attacker = entity(5);
        var victim = entity(6);
        world.add(victim, lastAttacker(attacker));
        kin.script("first", call -> {
            call.commands().destroy(prey);
            call.commands().destroy(root);
            call.commands().destroy(attacker);
        });
        kin.clear();

        lineage.tick(1);

        assertThat(kin.entries(""))
                .containsSubsequence("first", "barrier", "lost 2", "destroyed 1", "second")
                .containsSubsequence("barrier", "orphaned 4", "destroyed 3", "destroyed 4", "second")
                .containsSubsequence("barrier", "destroyed 5", "second");
        assertThat(world.has(hunter, Targets.class)).isFalse();
        assertThat(world.isAlive(child)).isFalse();
        assertThat(attackerOf(victim)).isEqualTo(attacker);
        assertThatThrownBy(() -> attackers.nextSource(victim)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aRecycledTargetIndexHasNoSources() {
        var attacker = entity(1);
        var victim = entity(2);
        world.add(victim, lastAttacker(attacker));
        world.destroy(attacker);

        var newcomer = world.create();

        assertThat((int) newcomer).as("the index is recycled").isEqualTo((int) attacker);
        assertThat(newcomer).isNotEqualTo(attacker);
        assertThat(attackers.firstSource(newcomer)).isZero();
        var follower = entity(3);
        world.add(follower, lastAttacker(newcomer));
        assertThat(sources(attackers, newcomer)).containsExactly(follower);
        assertThat(attackerOf(victim)).isEqualTo(attacker);
    }

    @Test
    void aSelfReferencingRelationshipIsDestroyedOnce() {
        var looped = entity(1);
        world.add(looped, childOf(looped));
        var hunter = entity(2);
        world.add(hunter, targets(hunter, 1));
        assertThat(sources(parents, looped)).containsExactly(looped);
        var count = world.entityCount();
        kin.clear();

        world.destroy(looped);
        world.destroy(hunter);

        assertThat(world.isAlive(looped)).isFalse();
        assertThat(world.isAlive(hunter)).isFalse();
        assertThat(world.entityCount()).isEqualTo(count - 2);
        assertThat(kin.entries("destroyed ")).containsExactly("destroyed 1", "destroyed 2");
    }

    @Test
    void policiesApplyInRelationshipIdOrderThenListOrderThenFirstInFirstOut() {
        var target = entity(1);
        var child1 = entity(2);
        var child2 = entity(3);
        world.add(child1, childOf(target));
        world.add(child2, childOf(target));
        var inner1 = entity(4);
        var inner2 = entity(5);
        world.add(inner1, within(target));
        world.add(inner2, within(target));
        var grandchild = entity(6);
        world.add(grandchild, childOf(child1));
        var nested = entity(7);
        world.add(nested, childOf(inner1));
        var hunter = entity(8);
        world.add(hunter, targets(target, 1));
        var order = breadthFirst(target, List.of(parents, zones));
        var destroyed = ids("destroyed ", order);
        kin.clear();

        world.destroy(target);

        // ChildOf's id is below Within's (ids follow binary names), so the children come before the inner entities.
        assertThat(order).containsSubsequence(child1, inner1, grandchild, nested);
        assertThat(order.subList(1, 5)).containsExactlyInAnyOrder(child1, child2, inner1, inner2);
        assertThat(kin.entries("destroyed ")).containsExactlyElementsOf(destroyed);
        assertThat(kin.entries("lost ")).containsExactly("lost 8");
        assertThat(world.isAlive(hunter)).isTrue();
    }

    // The destruction order the policies give: the target, then each relationship's sources in id order, each list
    // in list order, then the same for each destroyed source, first in first out.
    private static List<Long> breadthFirst(long target, List<RelationStore<?>> destroying) {
        var order = new ArrayList<Long>();
        var queue = new ArrayDeque<Long>();
        queue.add(target);
        while (!queue.isEmpty()) {
            var next = queue.poll();
            if (order.contains(next)) {
                continue;
            }
            order.add(next);
            for (var store : destroying) {
                queue.addAll(sources(store, next));
            }
        }
        return order;
    }

    private long attackerOf(long victim) {
        var value = new LastAttacker();
        world.store(LastAttacker.class).read(victim, value);
        return value.attacker;
    }
}
