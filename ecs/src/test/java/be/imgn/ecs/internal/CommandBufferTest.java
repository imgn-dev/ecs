package be.imgn.ecs.internal;

import static be.imgn.ecs.internal.Fixtures.described;
import static be.imgn.ecs.internal.Fixtures.health;
import static be.imgn.ecs.internal.Fixtures.id;
import static be.imgn.ecs.internal.Fixtures.points;
import static be.imgn.ecs.internal.Fixtures.position;
import static be.imgn.ecs.internal.Fixtures.x;
import static be.imgn.ecs.internal.Fixtures.y;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.components.Frozen;
import be.imgn.ecs.components.FrozenStore;
import be.imgn.ecs.components.Health;
import be.imgn.ecs.components.HealthStore;
import be.imgn.ecs.components.Position;
import be.imgn.ecs.components.PositionStore;
import be.imgn.ecs.components.Velocity;
import org.junit.jupiter.api.Test;

/// Buffers recorded and applied directly, outside ticks: the recording flag is set by hand.
class CommandBufferTest {

    private static final long SEQUENCE = 0xFFFF_FFFFL;

    private final WorldImpl world = Fixtures.world();

    private CommandBuffer buffer() {
        var buffer = CommandBuffer.newBuffer(world);
        buffer.recording(true);
        return buffer;
    }

    private void flush(CommandBuffer... buffers) {
        world.flusher().flush(buffers, 0, buffers.length);
    }

    private PositionStore positions(CommandBuffer owner) {
        return new PositionStore(world.support(), id(world, Position.class), false, owner.commands());
    }

    private HealthStore healths(CommandBuffer owner) {
        return new HealthStore(world.support(), id(world, Health.class), false, owner.commands());
    }

    private FrozenStore frozen(CommandBuffer owner) {
        return new FrozenStore(world.support(), id(world, Frozen.class), false, owner.commands());
    }

    private Velocity velocity(float dx) {
        var velocity = world.newValue(Velocity.class);
        velocity.dx(dx);
        return velocity;
    }

    private float dx(long entity) {
        var table = world.tableOf(entity);
        return table.floats(table.column(id(world, Velocity.class)))[world.rowOf(entity)];
    }

    @Test
    void aProvisionalHandleHoldsBit63TheBufferIdAndASequence() {
        var first = buffer();
        var second = buffer();

        var handle = first.commands().create();
        var next = first.commands().create();
        var other = second.commands().create();

        assertThat(handle).isNegative();
        assertThat((handle >>> 32) & Integer.MAX_VALUE).isEqualTo(first.id());
        assertThat(handle & SEQUENCE).isZero();
        assertThat(next & SEQUENCE).isEqualTo(1);
        assertThat(second.id()).isNotEqualTo(first.id());
        assertThat((other >>> 32) & Integer.MAX_VALUE).isEqualTo(second.id());
        assertThat(other).isNotIn(handle, next);
    }

    @Test
    void sequencesContinueAcrossFlushes() {
        var buffer = buffer();
        buffer.commands().create();
        buffer.commands().create();
        flush(buffer);

        var handle = buffer.commands().create();

        assertThat(handle & SEQUENCE).isEqualTo(2);
        flush(buffer);
        assertThat(world.entityCount()).isEqualTo(3);
    }

    @Test
    void aRangeOpeningWithFewerThan2pow31SequencesLeftTakesAFreshId() {
        var buffer = buffer();
        var positions = positions(buffer);
        var old = buffer.id();
        buffer.nextSequence(1L << 31);
        var first = buffer.commands().create();
        var second = buffer.commands().create();
        positions.add(buffer.commands(), first, position(world, 1, 0));
        positions.add(buffer.commands(), second, position(world, 2, 0));

        flush(buffer);

        assertThat(first & SEQUENCE).isEqualTo(1L << 31);
        assertThat(world.entityCount()).isEqualTo(2);
        var table = world.tables().get(world.tables().root().addTarget(id(world, Position.class)));
        assertThat(table.size()).isEqualTo(2);
        assertThat(table.floats(table.column(id(world, Position.class)))).startsWith(1f, 2f);
        assertThat(buffer.id()).isNotEqualTo(old);
        assertThat(world.bufferIds().get(old)).isNull();
        assertThat(world.bufferIds().get(buffer.id())).isSameAs(buffer);

        var fresh = buffer.commands().create();
        positions.add(buffer.commands(), fresh, position(world, 3, 0));
        flush(buffer);

        assertThat((fresh >>> 32) & Integer.MAX_VALUE).isEqualTo(buffer.id());
        assertThat(fresh & SEQUENCE).isZero();
        assertThat(table.size()).isEqualTo(3);
        assertThat(table.floats(table.column(id(world, Position.class)))[2]).isEqualTo(3f);
    }

    @Test
    void exhaustedIdsThrowAndADiscardDoesNot() {
        world.bufferIds().next(Integer.MAX_VALUE);
        var buffer = buffer();
        assertThat(buffer.id()).isEqualTo(Integer.MAX_VALUE);
        assertThatThrownBy(() -> CommandBuffer.newBuffer(world))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("exhausted");

        buffer.nextSequence(1L << 31);
        buffer.commands().create();
        buffer.discard();
        buffer.commands().create();

        assertThatThrownBy(() -> flush(buffer))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("exhausted");
        assertThat(world.entityCount()).isEqualTo(1);

        // A discard that keeps the last sequences' id leaves no sequence for the next create.
        buffer.nextSequence((1L << 32) - 1);
        buffer.commands().create();
        buffer.discard();

        assertThatThrownBy(() -> buffer.commands().create())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The world's command buffer ids are exhausted, and this buffer has no sequence left under"
                        + " its id");
        assertThat(buffer.size()).isZero();
    }

    @Test
    void aProvisionalHandleIsStaleOnceItsBufferIsAppliedOrDiscarded() {
        var buffer = buffer();
        var positions = positions(buffer);
        var applied = buffer.commands().create();
        flush(buffer);
        var discarded = buffer.commands().create();
        buffer.discard();

        for (var stale : new long[] {applied, discarded}) {
            assertThatThrownBy(() -> buffer.commands().destroy(stale))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("stale");
            assertThatThrownBy(() -> positions.add(buffer.commands(), stale, position(world, 0, 0)))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> positions.remove(buffer.commands(), stale))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        assertThat(buffer.size()).isZero();
        assertThatThrownBy(() -> buffer.commands().destroy(Long.MIN_VALUE | 77L << 32))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void growthKeepsTheCapacity() {
        var buffer = buffer();
        var healths = healths(buffer);
        for (var i = 0; i < 40; i++) {
            healths.add(buffer.commands(), buffer.commands().create(), health(i, 0, "h"));
        }
        var capacity = buffer.capacity();
        var table = buffer.table(id(world, Health.class));
        var tableCapacity = table.capacity();

        flush(buffer);

        assertThat(capacity).isGreaterThanOrEqualTo(80);
        assertThat(tableCapacity).isGreaterThanOrEqualTo(40);
        assertThat(buffer.size()).isZero();
        assertThat(buffer.capacity()).isEqualTo(capacity);
        assertThat(buffer.table(id(world, Health.class))).isSameAs(table);
        assertThat(table.size()).isZero();
        assertThat(table.capacity()).isEqualTo(tableCapacity);
        assertThat(world.entityCount()).isEqualTo(40);
    }

    @Test
    void referenceCellsAreNullAfterApplyAndAfterDiscard() {
        var buffer = buffer();
        var healths = healths(buffer);
        var entity = world.create();

        healths.add(buffer.commands(), entity, health(1, 2, "applied"));
        var table = buffer.table(id(world, Health.class));
        assertThat(table.references(2)[0]).isEqualTo("applied");
        flush(buffer);
        assertThat(table.references(2)).containsOnlyNulls();
        assertThat(described(world, entity)).isEqualTo("applied:2");

        healths.add(buffer.commands(), entity, health(1, 2, "discarded"));
        assertThat(table.references(2)[0]).isEqualTo("discarded");
        buffer.discard();
        assertThat(table.references(2)).containsOnlyNulls();
        assertThat(described(world, entity)).isEqualTo("applied:2");
    }

    @Test
    void appliesInRecordOrder() {
        var buffer = buffer();
        var healths = healths(buffer);
        var positions = positions(buffer);
        var entity = world.create();
        var first = buffer.commands().create();
        var second = buffer.commands().create();
        healths.add(buffer.commands(), entity, health(1, 0, ""));
        healths.add(buffer.commands(), entity, health(2, 0, ""));
        positions.add(buffer.commands(), second, position(world, 2, 0));
        positions.add(buffer.commands(), first, position(world, 1, 0));

        flush(buffer);

        assertThat(points(world, entity)).isEqualTo(2);
        var table = world.tables().get(world.tables().root().addTarget(id(world, Position.class)));
        assertThat(table.floats(table.column(id(world, Position.class)))).startsWith(2f, 1f);
        var entities = table.entities();
        assertThat(EntityRecords.index(entities[0])).isGreaterThan(EntityRecords.index(entities[1]));
    }

    @Test
    void aProvisionalHandleOfAnEarlierBufferResolvesInALaterOne() {
        var creator = buffer();
        var user = buffer();
        var handle = creator.commands().create();
        positions(user).add(user.commands(), handle, position(world, 7, 0));
        user.commands().destroy(world.create());

        flush(creator, user);

        assertThat(world.entityCount()).isEqualTo(1);
        var table = world.tables().get(world.tables().root().addTarget(id(world, Position.class)));
        assertThat(table.size()).isEqualTo(1);
        assertThat(x(world, table.entities()[0])).isEqualTo(7f);
    }

    @Test
    void createThenDestroyOfOneProvisionalHandleLeavesNothing() {
        var buffer = buffer();
        var handle = buffer.commands().create();
        positions(buffer).add(buffer.commands(), handle, position(world, 1, 1));
        buffer.commands().destroy(handle);

        flush(buffer);

        assertThat(world.entityCount()).isZero();
        assertThat(world.tables().root().size()).isZero();
    }

    @Test
    void operationsOnAnEntityDestroyedEarlierInTheFlushAreSkipped() {
        var entity = world.create();
        world.add(entity, position(world, 1, 1));
        var destroyer = buffer();
        var late = buffer();
        destroyer.commands().destroy(entity);
        destroyer.commands().destroy(entity);
        positions(late).add(late.commands(), entity, position(world, 2, 2));
        healths(late).add(late.commands(), entity);
        positions(late).remove(late.commands(), entity);
        late.commands().destroy(entity);

        flush(destroyer, late);

        assertThat(world.isAlive(entity)).isFalse();
        assertThat(world.entityCount()).isZero();
    }

    @Test
    void aCreationAndTheRunAfterItGoStraightToTheFinalTable() {
        var buffer = buffer();
        var handle = buffer.commands().create();
        positions(buffer).add(buffer.commands(), handle, position(world, 1, 2));
        healths(buffer).add(buffer.commands(), handle, health(5, 3, "run"));
        frozen(buffer).add(buffer.commands(), handle);

        flush(buffer);

        var tables = world.tables();
        assertThat(tables.count()).isEqualTo(4);
        assertThat(tables.get(1).contains(id(world, Position.class))).isTrue();
        assertThat(tables.get(2).contains(id(world, Health.class))).isTrue();
        assertThat(tables.get(3).contains(id(world, Frozen.class))).isTrue();
        for (var id = 0; id < 3; id++) {
            assertThat(tables.get(id).size()).isZero();
            assertThat(tables.get(id).capacity()).isEqualTo(16);
        }
        var table = tables.get(3);
        assertThat(table.size()).isEqualTo(1);
        var entity = table.entities()[0];
        assertThat(world.tableOf(entity)).isSameAs(table);
        assertThat(x(world, entity)).isEqualTo(1f);
        assertThat(y(world, entity)).isEqualTo(2f);
        assertThat(points(world, entity)).isEqualTo(5);
        assertThat(described(world, entity)).isEqualTo("run:3");
    }

    @Test
    void aCreationWithARunThenItsDestructionLeavesNothing() {
        var buffer = buffer();
        var handle = buffer.commands().create();
        positions(buffer).add(buffer.commands(), handle, position(world, 1, 1));
        healths(buffer).add(buffer.commands(), handle);
        frozen(buffer).add(buffer.commands(), handle);
        buffer.commands().destroy(handle);

        flush(buffer);

        assertThat(world.entityCount()).isZero();
        for (var id = 0; id < world.tables().count(); id++) {
            assertThat(world.tables().get(id).size()).isZero();
        }
    }

    @Test
    void anAddThenARemoveOfOneComponentInARunCancelUnlessAddedAgain() {
        var buffer = buffer();
        var positions = positions(buffer);
        var removed = buffer.commands().create();
        positions.add(buffer.commands(), removed, position(world, 1, 1));
        healths(buffer).add(buffer.commands(), removed, health(4, 0, ""));
        positions.remove(buffer.commands(), removed);
        var readded = buffer.commands().create();
        positions.add(buffer.commands(), readded, position(world, 1, 1));
        positions.remove(buffer.commands(), readded);
        positions.add(buffer.commands(), readded, position(world, 2, 3));

        flush(buffer);

        var tables = world.tables();
        var positionOnly = tables.get(tables.root().addTarget(id(world, Position.class)));
        var both = tables.get(positionOnly.addTarget(id(world, Health.class)));
        var healthOnly = tables.get(both.removeTarget(id(world, Position.class)));
        assertThat(both.size()).isZero();
        assertThat(healthOnly.size()).isEqualTo(1);
        var first = healthOnly.entities()[0];
        assertThat(world.has(first, Position.class)).isFalse();
        assertThat(points(world, first)).isEqualTo(4);
        assertThat(positionOnly.size()).isEqualTo(1);
        var second = positionOnly.entities()[0];
        assertThat(x(world, second)).isEqualTo(2f);
        assertThat(y(world, second)).isEqualTo(3f);
    }

    @Test
    void aRunOfALiveEntityMovesItOnceAndKeepsItsOtherValues() {
        var entity = world.create();
        world.add(entity, position(world, 1, 2));
        world.add(entity, velocity(7));
        var other = world.create();
        world.add(other, position(world, 5, 6));
        world.add(other, velocity(8));
        var source = world.tableOf(entity);
        var buffer = buffer();

        healths(buffer).add(buffer.commands(), entity, health(5, 0, ""));
        positions(buffer).remove(buffer.commands(), entity);
        frozen(buffer).add(buffer.commands(), entity);
        flush(buffer);

        assertThat(world.has(entity, Position.class)).isFalse();
        assertThat(world.has(entity, Frozen.class)).isTrue();
        assertThat(points(world, entity)).isEqualTo(5);
        assertThat(dx(entity)).isEqualTo(7f);
        assertThat(world.tableOf(entity).size()).isEqualTo(1);
        assertThat(source.size()).isEqualTo(1);
        assertThat(world.rowOf(other)).isZero();
        assertThat(x(world, other)).isEqualTo(5f);
    }

    @Test
    void aRunBackToTheEntitysTableMovesItsRowAsOneByOne() {
        var entity = world.create();
        world.add(entity, position(world, 1, 2));
        var other = world.create();
        world.add(other, position(world, 3, 4));
        var buffer = buffer();

        positions(buffer).remove(buffer.commands(), entity);
        positions(buffer).add(buffer.commands(), entity, position(world, 9, 9));
        flush(buffer);

        assertThat(world.tableOf(entity)).isSameAs(world.tableOf(other));
        assertThat(world.rowOf(other)).isZero();
        assertThat(world.rowOf(entity)).isEqualTo(1);
        assertThat(x(world, entity)).isEqualTo(9f);
        assertThat(x(world, other)).isEqualTo(3f);
    }

    @Test
    void operationsInterleavedBetweenEntitiesApplyInRecordOrder() {
        var buffer = buffer();
        var positions = positions(buffer);
        var first = buffer.commands().create();
        var second = buffer.commands().create();
        positions.add(buffer.commands(), first, position(world, 1, 0));
        positions.add(buffer.commands(), second, position(world, 2, 0));
        healths(buffer).add(buffer.commands(), first, health(3, 0, ""));

        flush(buffer);

        var positionOnly = world.tables().get(world.tables().root().addTarget(id(world, Position.class)));
        assertThat(positionOnly.size()).isEqualTo(1);
        var b = positionOnly.entities()[0];
        assertThat(x(world, b)).isEqualTo(2f);
        var both = world.tables().get(positionOnly.addTarget(id(world, Health.class)));
        assertThat(both.size()).isEqualTo(1);
        var a = both.entities()[0];
        assertThat(x(world, a)).isEqualTo(1f);
        assertThat(points(world, a)).isEqualTo(3);
        assertThat(EntityRecords.index(a)).isLessThan(EntityRecords.index(b));
    }

    @Test
    void repeatedRunsEachCopyTheirOwnValues() {
        var buffer = buffer();
        for (var i = 0; i < 3; i++) {
            var handle = buffer.commands().create();
            positions(buffer).add(buffer.commands(), handle, position(world, i, -i));
            healths(buffer).add(buffer.commands(), handle, health(10 + i, i, "r"));
            frozen(buffer).add(buffer.commands(), handle);
        }

        flush(buffer);

        assertThat(world.tables().count()).isEqualTo(4);
        var table = world.tables().get(3);
        assertThat(table.size()).isEqualTo(3);
        for (var row = 0; row < 3; row++) {
            var entity = table.entities()[row];
            assertThat(x(world, entity)).isEqualTo(row);
            assertThat(y(world, entity)).isEqualTo(-row);
            assertThat(points(world, entity)).isEqualTo(10 + row);
            assertThat(described(world, entity)).isEqualTo("r:" + row);
        }
    }

    @Test
    void aRunLikeThePreviousOneFromAnotherTableReachesItsOwnTarget() {
        var positioned = world.create();
        world.add(positioned, position(world, 1, 2));
        var moving = world.create();
        world.add(moving, velocity(3));
        var buffer = buffer();

        healths(buffer).add(buffer.commands(), positioned, health(4, 0, ""));
        healths(buffer).add(buffer.commands(), moving, health(5, 0, ""));
        flush(buffer);

        assertThat(world.has(positioned, Position.class)).isTrue();
        assertThat(world.has(positioned, Velocity.class)).isFalse();
        assertThat(points(world, positioned)).isEqualTo(4);
        assertThat(x(world, positioned)).isEqualTo(1f);
        assertThat(world.has(moving, Position.class)).isFalse();
        assertThat(world.has(moving, Velocity.class)).isTrue();
        assertThat(points(world, moving)).isEqualTo(5);
        assertThat(dx(moving)).isEqualTo(3f);
    }

    @Test
    void runsDifferingFromThePreviousOneInAnOperationOrInLengthReachTheirOwnTargets() {
        var buffer = buffer();
        var positions = positions(buffer);
        var both = buffer.commands().create();
        positions.add(buffer.commands(), both, position(world, 1, 0));
        healths(buffer).add(buffer.commands(), both, health(1, 0, ""));
        var removed = buffer.commands().create();
        positions.add(buffer.commands(), removed, position(world, 2, 0));
        positions.remove(buffer.commands(), removed);
        var longer = buffer.commands().create();
        positions.add(buffer.commands(), longer, position(world, 3, 0));
        healths(buffer).add(buffer.commands(), longer, health(3, 0, ""));
        frozen(buffer).add(buffer.commands(), longer);
        var shorter = buffer.commands().create();
        positions.add(buffer.commands(), shorter, position(world, 4, 0));

        flush(buffer);

        var entities = new long[4];
        for (var id = 0; id < world.tables().count(); id++) {
            var table = world.tables().get(id);
            for (var row = 0; row < table.size(); row++) {
                var entity = table.entities()[row];
                entities[EntityRecords.index(entity)] = entity;
            }
        }
        assertThat(world.entityCount()).isEqualTo(4);
        assertThat(x(world, entities[0])).isEqualTo(1f);
        assertThat(points(world, entities[0])).isEqualTo(1);
        assertThat(world.has(entities[0], Frozen.class)).isFalse();
        assertThat(world.tableOf(entities[1])).isSameAs(world.tables().root());
        assertThat(x(world, entities[2])).isEqualTo(3f);
        assertThat(points(world, entities[2])).isEqualTo(3);
        assertThat(world.has(entities[2], Frozen.class)).isTrue();
        assertThat(x(world, entities[3])).isEqualTo(4f);
        assertThat(world.has(entities[3], Health.class)).isFalse();
    }

    @Test
    void anAddAndARemoveOfOneComponentDoNotShareATarget() {
        var removed = world.create();
        world.add(removed, position(world, 1, 2));
        var overwritten = world.create();
        world.add(overwritten, position(world, 3, 4));
        var buffer = buffer();

        positions(buffer).remove(buffer.commands(), removed);
        positions(buffer).add(buffer.commands(), overwritten, position(world, 5, 6));
        flush(buffer);

        assertThat(world.has(removed, Position.class)).isFalse();
        assertThat(world.has(overwritten, Position.class)).isTrue();
        assertThat(x(world, overwritten)).isEqualTo(5f);
    }

    @Test
    void aRunOfALaterFlushAtTheSamePositionsIsLookedUpAgain() {
        var buffer = buffer();
        var first = buffer.commands().create();
        positions(buffer).add(buffer.commands(), first, position(world, 1, 0));
        flush(buffer);
        var second = buffer.commands().create();
        healths(buffer).add(buffer.commands(), second, health(2, 0, ""));
        flush(buffer);

        var positionOnly = world.tables().get(world.tables().root().addTarget(id(world, Position.class)));
        var healthOnly = world.tables().get(world.tables().root().addTarget(id(world, Health.class)));
        assertThat(positionOnly.size()).isEqualTo(1);
        assertThat(healthOnly.size()).isEqualTo(1);
        assertThat(points(world, healthOnly.entities()[0])).isEqualTo(2);
    }

    @Test
    void aProvisionalOperandFailingAfterARunLeavesTheRunAppliedAndNothingAfter() {
        var creator = buffer();
        var user = buffer();
        var late = creator.commands().create();
        var entity = world.create();
        var early = user.commands().create();
        positions(user).add(user.commands(), early, position(world, 1, 0));
        healths(user).add(user.commands(), entity, health(2, 0, ""));
        positions(user).add(user.commands(), late, position(world, 3, 0));
        positions(user).add(user.commands(), entity, position(world, 4, 0));
        world.flusher().reversed(true);
        try {
            assertThatThrownBy(() -> flush(creator, user))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("before the buffer that created it is applied");
        } finally {
            world.flusher().reversed(false);
            user.discard();
            creator.discard();
        }

        assertThat(world.entityCount()).isEqualTo(2);
        var positionOnly = world.tables().get(world.tables().root().addTarget(id(world, Position.class)));
        assertThat(positionOnly.size()).isEqualTo(1);
        assertThat(x(world, positionOnly.entities()[0])).isEqualTo(1f);
        assertThat(points(world, entity)).isEqualTo(2);
        assertThat(world.has(entity, Position.class)).isFalse();
    }

    @Test
    void anAddOfAPresentComponentOverwritesItInPlace() {
        var entity = world.create();
        world.add(entity, position(world, 1, 2));
        world.add(world.create(), position(world, 5, 6));
        var table = world.tableOf(entity);
        var row = world.rowOf(entity);
        var buffer = buffer();

        positions(buffer).add(buffer.commands(), entity, position(world, 3, 4));
        flush(buffer);

        assertThat(world.tableOf(entity)).isSameAs(table);
        assertThat(world.rowOf(entity)).isEqualTo(row);
        assertThat(x(world, entity)).isEqualTo(3f);
        assertThat(y(world, entity)).isEqualTo(4f);
    }

    @Test
    void aPresentTagAddIsANoOp() {
        var entity = world.create();
        var buffer = buffer();
        frozen(buffer).add(buffer.commands(), entity);
        flush(buffer);
        var table = world.tableOf(entity);
        var row = world.rowOf(entity);

        frozen(buffer).add(buffer.commands(), entity);
        frozen(buffer).add(buffer.commands(), entity, new Frozen());
        flush(buffer);

        assertThat(world.has(entity, Frozen.class)).isTrue();
        assertThat(world.tableOf(entity)).isSameAs(table);
        assertThat(world.rowOf(entity)).isEqualTo(row);
    }

    @Test
    void removesThroughCommandsAndAnAbsentRemoveIsANoOp() {
        var entity = world.create();
        world.add(entity, position(world, 1, 2));
        var buffer = buffer();

        positions(buffer).remove(buffer.commands(), entity);
        healths(buffer).remove(buffer.commands(), entity);
        frozen(buffer).remove(buffer.commands(), entity);
        flush(buffer);

        assertThat(world.has(entity, Position.class)).isFalse();
        assertThat(world.tableOf(entity)).isSameAs(world.tables().root());
    }

    @Test
    void aValueLessAddGivesTheDefaults() {
        var entity = world.create();
        var buffer = buffer();

        positions(buffer).add(buffer.commands(), entity);
        healths(buffer).add(buffer.commands(), entity);
        flush(buffer);

        assertThat(x(world, entity)).isZero();
        assertThat(y(world, entity)).isZero();
        assertThat(points(world, entity)).isEqualTo(100);
        assertThat(described(world, entity)).isEqualTo(":0");
    }

    @Test
    void aRecordedValueIsCopiedAtRecordTime() {
        var entity = world.create();
        var buffer = buffer();
        var health = health(5, 1, "first");
        var position = new WorldImplTest.OwnPosition();
        position.x(3);

        healths(buffer).add(buffer.commands(), entity, health);
        positions(buffer).add(buffer.commands(), entity, position);
        health.points = 9;
        health.equip(2, "second");
        position.x(4);
        flush(buffer);

        assertThat(points(world, entity)).isEqualTo(5);
        assertThat(described(world, entity)).isEqualTo("first:1");
        assertThat(x(world, entity)).isEqualTo(3f);
    }

    @Test
    void recordReturnsTheComponentTableWithTheAdditionInItsLastRow() {
        var buffer = buffer();
        var other = buffer();
        var support = world.support();
        var position = id(world, Position.class);
        var real = world.create();
        var own = buffer.commands().create();
        var foreign = other.commands().create();

        var table = support.record(buffer.commands(), real, position);
        assertThat(table).isSameAs(buffer.table(position));
        assertThat(table.size()).isEqualTo(1);
        assertThat(table.entities()[0]).isEqualTo(real);

        assertThat(support.record(buffer.commands(), own, position)).isSameAs(table);
        assertThat(support.record(buffer.commands(), foreign, position)).isSameAs(table);
        assertThat(table.size()).isEqualTo(3);
        assertThat(table.entities()[1]).isEqualTo(own);
        assertThat(table.entities()[2]).isEqualTo(foreign);
        // The creation, then the three additions.
        assertThat(buffer.size()).isEqualTo(4);
    }

    @Test
    void aThrowingCopyRecordsNothing() {
        var entity = world.create();
        var buffer = buffer();
        var failure = new IllegalStateException("no y");
        var throwing = new WorldImplTest.OwnPosition() {
            @Override
            public float y() {
                throw failure;
            }
        };

        assertThatThrownBy(() -> positions(buffer).add(buffer.commands(), entity, throwing))
                .isSameAs(failure);

        assertThat(buffer.size()).isZero();
        assertThat(buffer.table(id(world, Position.class)).size()).isZero();
        flush(buffer);
        assertThat(world.has(entity, Position.class)).isFalse();
    }

    @Test
    void recordingOnADeadRealHandleThrows() {
        var entity = world.create();
        world.destroy(entity);
        var buffer = buffer();
        var positions = positions(buffer);
        var commands = buffer.commands();

        assertThatThrownBy(() -> commands.destroy(entity))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not alive");
        assertThatThrownBy(() -> positions.add(commands, entity, position(world, 0, 0)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> positions.add(commands, entity)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> positions.remove(commands, entity)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> frozen(buffer).add(commands, entity)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> commands.destroy(0L)).isInstanceOf(IllegalArgumentException.class);
        assertThat(buffer.size()).isZero();
    }

    @Test
    void aReadStoreNeitherWritesNorRecords() {
        var entity = world.create();
        world.add(entity, position(world, 1, 2));
        var buffer = buffer();
        var commands = buffer.commands();
        var read = new PositionStore(world.support(), id(world, Position.class), true, commands);

        assertThatThrownBy(() -> read.write(entity, position(world, 3, 4)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("@Read");
        assertThatThrownBy(() -> read.add(commands, entity, position(world, 3, 4)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> read.add(commands, entity)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> read.remove(commands, entity)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> read.add(entity)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> read.remove(entity)).isInstanceOf(IllegalStateException.class);
        assertThat(buffer.size()).isZero();
        assertThat(x(world, entity)).isEqualTo(1f);
        var into = world.newValue(Position.class);
        read.read(entity, into);
        assertThat(into.y()).isEqualTo(2f);
    }

    @Test
    void aBufferThatDoesNotRecordRefusesEverythingBeforeRecording() {
        var entity = world.create();
        var buffer = buffer();
        buffer.recording(false);
        var commands = buffer.commands();

        assertThatThrownBy(commands::create)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("only while their system runs");
        assertThatThrownBy(() -> commands.destroy(entity)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> positions(buffer).add(commands, entity, position(world, 0, 0)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> positions(buffer).add(commands, entity)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> positions(buffer).remove(commands, entity)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> positions(buffer).write(entity, position(world, 0, 0)))
                .isInstanceOf(IllegalStateException.class);
        assertThat(buffer.size()).isZero();
    }
}
