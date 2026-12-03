package be.imgn.ecs.internal;

import be.imgn.ecs.Commands;
import be.imgn.ecs.spi.Table;
import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/// A member's buffer of structural changes, behind its [Commands]: columnar operation arrays, plus one table per
/// added component holding the recorded values, all growing by doubling and keeping their capacity.
///
/// A provisional handle is bit 63, the buffer's 31-bit id, then a 32-bit sequence. Sequences never restart under an
/// id. The buffer accepts its handles of the current range only, the sequences issued since the range opened; a
/// range opens when the buffer is created, applied or discarded, and takes a fresh id first when fewer than 2^31
/// sequences are left under the current one, so a range never spans two ids.
public final class CommandBuffer {

    private static final byte CREATE = 0;
    private static final byte DESTROY = 1;
    private static final byte ADD = 2;
    private static final byte REMOVE = 3;
    private static final int INITIAL_CAPACITY = 16;
    private static final long SEQUENCES = 1L << Integer.SIZE;
    private static final long MIN_SEQUENCES_LEFT = 1L << 31;
    private static final long MAX_CREATES = Integer.MAX_VALUE;
    private static final long SEQUENCE_MASK = 0xFFFF_FFFFL;

    private final WorldImpl world;
    private final BufferIds ids;
    private final Commands commands;

    private byte[] ops = new byte[INITIAL_CAPACITY];
    private long[] operands = new long[INITIAL_CAPACITY];
    private int[] components = new int[INITIAL_CAPACITY];
    // The row of an add's value in the buffer's table of its component.
    private int[] slots = new int[INITIAL_CAPACITY];
    private int count;
    // Indexed by component id, created on the first add of the component.
    private final @Nullable Table[] tables;

    private boolean recording;
    private int id;
    private long nextSequence;
    private long rangeStart;
    // The real handles of the range's creations applied so far, indexed by sequence minus rangeStart.
    private long[] resolved = new long[INITIAL_CAPACITY];
    private int applied;

    CommandBuffer(WorldImpl world) {
        this.world = world;
        ids = world.bufferIds();
        tables = new Table[world.componentCount()];
        id = ids.issue(this);
        commands = ApiAccess.commands().newCommands(this);
    }

    /// Returns the buffer's API view.
    Commands commands() {
        return commands;
    }

    /// Tells whether the buffer records, that is whether its owner runs.
    ///
    /// @return `true` while the owner runs
    public boolean recording() {
        return recording;
    }

    /// Sets the recording flag: on right before the owner runs, off right after.
    void recording(boolean recording) {
        this.recording = recording;
    }

    /// Records the creation of an entity.
    ///
    /// @return its provisional handle
    /// @throws IllegalStateException if the buffer does not record, or if its range is full
    public long create() {
        checkRecording();
        var offset = nextSequence - rangeStart;
        if (offset == MAX_CREATES || nextSequence == SEQUENCES) {
            throw new IllegalStateException("A buffer holds at most 2^31 - 1 creations between two flushes");
        }
        if (offset == resolved.length) {
            resolved = Arrays.copyOf(resolved, (int) Math.min(2L * resolved.length, MAX_CREATES));
        }
        var handle = Long.MIN_VALUE | (long) id << Integer.SIZE | nextSequence++;
        append(CREATE, handle, -1, -1);
        return handle;
    }

    /// Records the destruction of an entity.
    ///
    /// @param entity a real handle, or a provisional handle of the current range of its buffer
    /// @throws IllegalStateException if the buffer does not record
    /// @throws IllegalArgumentException if a real handle is not alive, or if a provisional handle is stale
    public void destroy(long entity) {
        checkRecording();
        checkOperand(entity);
        append(DESTROY, entity, -1, -1);
    }

    /// Records the addition of a component; returns the row of the component's table where the caller copies the
    /// value.
    int recordAdd(long entity, int componentId) {
        checkRecording();
        checkOperand(entity);
        var table = tables[componentId];
        if (table == null) {
            table = new Table(0, world.descriptors(), new int[] {componentId}, INITIAL_CAPACITY);
            tables[componentId] = table;
        }
        var slot = table.append(entity);
        append(ADD, entity, componentId, slot);
        return slot;
    }

    /// Drops the addition just recorded, whose value could not be copied.
    void unrecord() {
        count--;
        table(components[count]).swapRemove(slots[count]);
    }

    /// Records the removal of a component.
    void recordRemove(long entity, int componentId) {
        checkRecording();
        checkOperand(entity);
        append(REMOVE, entity, componentId, -1);
    }

    /// Returns the buffer's table of a component it recorded an addition of.
    Table table(int componentId) {
        var table = tables[componentId];
        if (table == null) {
            throw new IllegalStateException("No addition of component " + componentId + " was recorded");
        }
        return table;
    }

    /// Applies the operations to the world, in record order; an operation on an entity no longer alive is skipped.
    ///
    /// @throws IllegalStateException if a provisional operand does not resolve: see [#resolve(long)]
    void apply() {
        for (var i = 0; i < count; i++) {
            switch (ops[i]) {
                case CREATE -> resolved[applied++] = world.createEntity();
                case DESTROY -> {
                    var entity = resolve(operands[i]);
                    if (world.isAliveEntity(entity)) {
                        world.destroyEntity(entity);
                    }
                }
                case ADD -> {
                    var entity = resolve(operands[i]);
                    if (world.isAliveEntity(entity)) {
                        var component = components[i];
                        world.addFrom(entity, component, table(component), slots[i]);
                    }
                }
                default -> {
                    var entity = resolve(operands[i]);
                    if (world.isAliveEntity(entity)) {
                        world.removeComponent(entity, components[i]);
                    }
                }
            }
        }
    }

    /// Empties the buffer after it was applied and closes its range; the next range opens, under a fresh id if
    /// fewer than 2^31 sequences are left under the current one.
    ///
    /// @throws IllegalStateException if a fresh id is needed and every id was issued
    void reset() {
        if (!close()) {
            throw new IllegalStateException("The world's command buffer ids are exhausted");
        }
    }

    /// Empties the buffer without applying it and closes its range, as [#reset()] does, but never throws: if a
    /// fresh id is needed and none is left, the next range opens under the current id, and the next reset tries
    /// again.
    void discard() {
        close();
    }

    // Returns false if a fresh id was needed and none is left.
    private boolean close() {
        applied = 0;
        if (count == 0 && nextSequence == rangeStart) {
            return true;
        }
        count = 0;
        for (var table : tables) {
            if (table != null && table.size() != 0) {
                table.clear();
            }
        }
        rangeStart = nextSequence;
        if (SEQUENCES - nextSequence < MIN_SEQUENCES_LEFT) {
            if (!ids.available()) {
                return false;
            }
            var fresh = ids.issue(this);
            ids.retire(id);
            id = fresh;
            nextSequence = 0;
            rangeStart = 0;
        }
        return true;
    }

    /// Returns the buffer's id.
    int id() {
        return id;
    }

    /// Returns the number of recorded operations.
    int size() {
        return count;
    }

    /// Returns the capacity of the operation arrays.
    int capacity() {
        return ops.length;
    }

    /// Opens the range at a sequence, on an empty buffer; for tests of id renewal, which would otherwise take 2^31
    /// creations.
    void nextSequence(long sequence) {
        nextSequence = sequence;
        rangeStart = sequence;
    }

    // A provisional operand resolves only if its buffer has applied its creation in this flush: an earlier buffer
    // of the flush, or this one earlier in record order. Anything else would read a slot of an earlier flush.
    private long resolve(long operand) {
        if (operand >= 0) {
            return operand;
        }
        var owner = ids.get(bufferId(operand));
        if (owner == null || Long.compareUnsigned((operand & SEQUENCE_MASK) - owner.rangeStart, owner.applied) >= 0) {
            throw new IllegalStateException(
                    "Provisional handle " + operand + " is used before the buffer that created it is applied");
        }
        return owner.resolved[(int) ((operand & SEQUENCE_MASK) - owner.rangeStart)];
    }

    private void checkRecording() {
        if (!recording) {
            throw new IllegalStateException("Commands record only while their system runs");
        }
    }

    private void checkOperand(long entity) {
        if (entity < 0) {
            var owner = ids.get(bufferId(entity));
            if (owner == null
                    || Long.compareUnsigned(
                                    (entity & SEQUENCE_MASK) - owner.rangeStart, owner.nextSequence - owner.rangeStart)
                            >= 0) {
                throw new IllegalArgumentException("Provisional handle " + entity
                        + " is stale: it is valid only until its buffer is applied or discarded");
            }
        } else if (!world.isAliveEntity(entity)) {
            throw new IllegalArgumentException("Entity " + entity + " is not alive");
        }
    }

    private void append(byte op, long operand, int component, int slot) {
        if (count == ops.length) {
            var capacity = count * 2;
            ops = Arrays.copyOf(ops, capacity);
            operands = Arrays.copyOf(operands, capacity);
            components = Arrays.copyOf(components, capacity);
            slots = Arrays.copyOf(slots, capacity);
        }
        ops[count] = op;
        operands[count] = operand;
        components[count] = component;
        slots[count] = slot;
        count++;
    }

    private static int bufferId(long provisional) {
        return (int) (provisional >>> Integer.SIZE) & Integer.MAX_VALUE;
    }
}
