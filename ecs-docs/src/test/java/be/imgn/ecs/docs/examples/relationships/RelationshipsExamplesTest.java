package be.imgn.ecs.docs.examples.relationships;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.ChildOf;
import be.imgn.ecs.Engine;
import be.imgn.ecs.World;
import be.imgn.inject.Injector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class RelationshipsExamplesTest {

    private final Injector injector = Injector.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void aSquadRecruitedWithProvisionalHandlesCountsItsMembersInTheSameTick() {
        engine.systems(Muster.class).tick(1);

        var leaders = world.query(Aspect.with(Leader.class, Squad.class));
        assertThat(leaders.count()).isOne();
        var squad = world.newValue(Squad.class);
        long leader = 0L;
        try (var cursor = leaders.cursor()) {
            while (cursor.next()) {
                leader = cursor.entity();
            }
        }
        world.store(Squad.class).read(leader, squad);
        assertThat(squad.members()).isEqualTo(3);

        world.destroy(leader);
        assertThat(world.entityCount()).isZero();
    }

    @Test
    void childrenAreWalkedAndDestroyedWithTheirParent() {
        long parent = world.create();
        long child = world.create();
        var childOf = new ChildOf();
        childOf.parent = parent;
        world.add(child, childOf);
        long grandchild = world.create();
        childOf.parent = child;
        world.add(grandchild, childOf);

        var children = world.relationStore(ChildOf.class);
        assertThat(Hierarchy.descendants(children, parent)).isEqualTo(2);

        world.destroy(parent);
        assertThat(world.isAlive(child)).isFalse();
        assertThat(world.isAlive(grandchild)).isFalse();
    }

    @Test
    void aTargetDestroyedRemovesTheRelationshipFromItsSources() {
        long prey = world.create();
        long hunter = world.create();
        var targets = new Targets();
        targets.target = prey;
        world.add(hunter, targets);
        assertThat(world.relationStore(Targets.class).firstSource(prey)).isEqualTo(hunter);

        world.destroy(prey);

        assertThat(world.isAlive(hunter)).isTrue();
        assertThat(world.has(hunter, Targets.class)).isFalse();
    }

    @Test
    void aPlainReferenceIsNeitherFollowedNorCleared() {
        long sword = world.create();
        long hero = world.create();
        var owner = new Owner();
        owner.owner = hero;
        world.add(sword, owner);

        world.destroy(hero);

        world.store(Owner.class).read(sword, owner);
        assertThat(owner.owner).isEqualTo(hero);
        assertThat(world.isAlive(owner.owner)).isFalse();
    }

    @Test
    void aDeadTargetIsRefusedBetweenTicks() {
        long prey = world.create();
        world.destroy(prey);
        long hunter = world.create();
        var targets = new Targets();
        targets.target = prey;

        assertThatThrownBy(() -> world.add(hunter, targets)).isInstanceOf(IllegalArgumentException.class);
    }
}
