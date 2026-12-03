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
import org.junit.jupiter.api.Test;

/// Buffers recorded and applied directly, outside ticks: the recording flag is set by hand.
class CommandBufferTest {

    private static final long SEQUENCE = 0xFFFF_FFFFL;

    private final WorldImpl world = Fixtures.world();

    private CommandBuffer buffer() {
        var buffer = new CommandBuffer(world);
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
        assertThatThrownBy(() -> new CommandBuffer(world))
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
