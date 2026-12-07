package be.imgn.ecs.internal;

import static java.util.Objects.requireNonNull;

import be.imgn.ecs.Activatable;
import be.imgn.ecs.Commands;
import be.imgn.ecs.OnTargetDestroyed;
import be.imgn.ecs.Template;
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
public abstract sealed class CommandBuffer extends LeftPadding permits PaddedCommandBuffer {

    // An operation's code: the operation in the low OP_BITS bits, the component of an add or a remove above them,
    // so component ids stay below 2^28. Only a creation, a spawn, an add or a remove opens a run, and only adds and
    // removes, from ADD up, join one; an activation operation is a run of its own.
    private static final int CREATE = 0;
    private static final int SPAWN = 1;
    private static final int DESTROY = 2;
    private static final int ACTIVATE = 3;
    private static final int DEACTIVATE = 4;
    private static final int ADD = 5;
    private static final int REMOVE = 6;
    private static final int OP_BITS = 3;
    private static final int OP_MASK = (1 << OP_BITS) - 1;
    private static final int INITIAL_CAPACITY = 16;
    private static final long SEQUENCES = 1L << Integer.SIZE;
    private static final long MIN_SEQUENCES_LEFT = 1L << 31;
    private static final long MAX_CREATES = Integer.MAX_VALUE;
    private static final long SEQUENCE_MASK = 0xFFFF_FFFFL;
    // What remap(int, int, long) found in a run.
    private static final int RELATION = 1;
    private static final int OWN = 2;
    private static final int DEAD = 4;
    // The elements past their capacity a chunk buffer's arrays keep unwritten, 128 bytes or more: chunk buffers are
    // written by several threads at once, and must never share a written cache line.
    private static final int RESERVE_INTS = 32;
    private static final int RESERVE_LONGS = 16;
    private static final int RESERVE_REFERENCES = 32;
    private static final int RESERVE_ROWS = 128;

    private final WorldImpl world;
    private final BufferIds ids;
    private final Commands commands;
    private final String notRecording;

    private int[] codes;
    private long[] operands;
    // The row of an add's value in the buffer's table of its component, the index of an activation operation's
    // target in switches, or of a spawn's template in spawns.
    private int[] slots;
    private int count;
    // The capacities: the number of elements before the arrays grow, short of their reserve.
    private int limit;
    private int switchLimit;
    private int spawnLimit;
    private final boolean reserved;
    // The volume of the chunk buffers of a @Parallel system: an overflowing chunk buffer grows to at least it.
    private @Nullable ChunkVolume volume;
    // The targets of the activation operations, cleared with the buffer so it keeps no system past its flush.
    private @Nullable Switch[] switches;
    private int switchCount;
    // The templates of the spawns, cleared with the buffer.
    private @Nullable TemplateState[] spawns;
    private int spawnCount;
    // Indexed by component id, created on the first add of the component.
    private final @Nullable Table[] tables;

    private boolean recording;
    private int id;
    private long nextSequence;
    private long rangeStart;
    // The real handles of the range's creations applied so far, indexed by sequence minus rangeStart.
    private long[] resolved = new long[INITIAL_CAPACITY];
    private int applied;

    // The last run of the current apply that was looked up: from memoSource through the operations of
    // [memoFrom, memoFrom + memoLength) to memoTarget, and the copies of its added values there. A run of the same
    // operations from the same table reaches the same table and copies into the same columns, so it skips the
    // lookups: a transition is a chain of dependent loads per operation, where comparing the operations is not.
    private @Nullable Table memoSource;
    private @Nullable Table memoTarget;
    private int memoFrom;
    private int memoLength;
    // One copy per cell of an added value that memoTarget holds, in record order: the add's offset in the run, its
    // buffer table and column there, and memoTarget's column.
    private int copies;
    private int[] copyOffsets = new int[INITIAL_CAPACITY];
    private @Nullable Table[] copySources = new Table[INITIAL_CAPACITY];
    private int[] copySourceColumns = new int[INITIAL_CAPACITY];
    private int[] copyColumns = new int[INITIAL_CAPACITY];
    // The relationships a coalesced run touches, each once: its id, or its complement if the entity lacked it before
    // the run, and the entity's target before the run.
    private int[] relationComponents = new int[INITIAL_CAPACITY];
    private long[] relationTargets = new long[INITIAL_CAPACITY];
    private int relationCount;

    /// Creates a buffer whose recording calls throw with a message of its own while it does not record.
    ///
    /// @param reserved whether every array keeps 128 bytes past its capacity unwritten, for a chunk buffer
    CommandBuffer(WorldImpl world, String notRecording, boolean reserved) {
        this.world = world;
        this.notRecording = notRecording;
        this.reserved = reserved;
        limit = INITIAL_CAPACITY;
        switchLimit = INITIAL_CAPACITY;
        spawnLimit = INITIAL_CAPACITY;
        codes = new int[INITIAL_CAPACITY + ints()];
        operands = new long[INITIAL_CAPACITY + longs()];
        slots = new int[INITIAL_CAPACITY + ints()];
        switches = new Switch[INITIAL_CAPACITY + references()];
        spawns = new TemplateState[INITIAL_CAPACITY + references()];
        ids = world.bufferIds();
        tables = new Table[world.componentCount()];
        id = ids.issue(this);
        commands = ApiAccess.commands().newCommands(this);
    }

    /// Creates a member's buffer.
    static CommandBuffer newBuffer(WorldImpl world) {
        return newBuffer(world, "Commands record only while their system runs");
    }

    /// Creates a buffer whose recording calls throw with a message of its own while it does not record.
    static CommandBuffer newBuffer(WorldImpl world, String notRecording) {
        return new PaddedCommandBuffer(world, notRecording, false);
    }

    /// Creates a chunk buffer of a `@Parallel` system, whose arrays keep their last 128 bytes unwritten and which
    /// grows to at least the system's volume when it overflows.
    static CommandBuffer newChunkBuffer(WorldImpl world, ChunkVolume volume) {
        CommandBuffer buffer = new PaddedCommandBuffer(world, "Commands record only while their chunk runs", true);
        buffer.volume = volume;
        return buffer;
    }

    private int ints() {
        return reserved ? RESERVE_INTS : 0;
    }

    private int longs() {
        return reserved ? RESERVE_LONGS : 0;
    }

    private int references() {
        return reserved ? RESERVE_REFERENCES : 0;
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
    /// @throws IllegalStateException if the buffer does not record, if its range is full, or if its id has no
    /// sequence left because a discard found no fresh id
    public long create() {
        checkRecording();
        var handle = nextHandle();
        append(CREATE, handle, -1);
        return handle;
    }

    /// Records the spawn of an entity of a template.
    ///
    /// @param template the template
    /// @return its provisional handle
    /// @throws IllegalStateException if the buffer does not record, checked first, or as [#create()] does
    /// @throws NullPointerException if `template` is `null`
    /// @throws IllegalArgumentException if another world built the template
    public long spawn(Template template) {
        checkRecording();
        requireNonNull(template, "template");
        var state = world.templateState(template);
        var handle = nextHandle();
        if (spawnCount == spawnLimit) {
            growSpawns(grown(spawnLimit, volume == null ? 0 : volume.spawns()));
        }
        spawns[spawnCount] = state;
        append(SPAWN, handle, spawnCount++);
        return handle;
    }

    // Issues the provisional handle of a creation or a spawn.
    private long nextHandle() {
        var offset = nextSequence - rangeStart;
        if (nextSequence == SEQUENCES) {
            throw new IllegalStateException(
                    "The world's command buffer ids are exhausted, and this buffer has no sequence left under its id");
        }
        if (offset == MAX_CREATES) {
            throw new IllegalStateException("A buffer holds at most 2^31 - 1 creations between two flushes");
        }
        if (offset == resolved.length) {
            resolved = Arrays.copyOf(resolved, (int) Math.min(2L * resolved.length, MAX_CREATES));
        }
        return Long.MIN_VALUE | (long) id << Integer.SIZE | nextSequence++;
    }

    /// Records the destruction of an entity.
    ///
    /// @param entity a real handle, or a provisional handle of the current range of its buffer
    /// @throws IllegalStateException if the buffer does not record
    /// @throws IllegalArgumentException if a real handle is not alive, or if a provisional handle is stale
    public void destroy(long entity) {
        checkRecording();
        checkOperand(entity);
        append(DESTROY, entity, -1);
    }

    /// Records the addition of a component; returns the component's table, whose last row is where the caller
    /// copies the value.
    Table recordAdd(long entity, int componentId) {
        checkRecording();
        checkOperand(entity);
        var table = tables[componentId];
        if (table == null) {
            table = newTable(componentId, INITIAL_CAPACITY);
        }
        append(componentId << OP_BITS | ADD, entity, table.append(entity));
        return table;
    }

    /// Records the activation or the deactivation of a handle's systems.
    ///
    /// @param target the handle
    /// @param active `true` to activate, `false` to deactivate
    /// @throws IllegalStateException if the buffer does not record
    /// @throws IllegalStateException if the engine was closed, checked next
    /// @throws IllegalArgumentException if `target` is a handle of another engine
    public void recordActivation(Activatable target, boolean active) {
        checkRecording();
        if (world.closed()) {
            throw new IllegalStateException("The engine is closed: its systems are no longer activated or deactivated");
        }
        if (!(target instanceof Switch toggle) || toggle.world() != world) {
            throw new IllegalArgumentException(target + " is a handle of another engine");
        }
        if (switchCount == switchLimit) {
            growSwitches(grown(switchLimit, volume == null ? 0 : volume.switches()));
        }
        switches[switchCount] = toggle;
        append(active ? ACTIVATE : DEACTIVATE, 0, switchCount++);
    }

    /// Drops the addition just recorded, whose value could not be copied.
    void unrecord() {
        count--;
        table(codes[count] >>> OP_BITS).swapRemove(slots[count]);
    }

    /// Records the removal of a component.
    void recordRemove(long entity, int componentId) {
        checkRecording();
        checkOperand(entity);
        append(componentId << OP_BITS | REMOVE, entity, -1);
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
    /// A run of adds and removes on one operand, and a creation with the run that follows it on the new entity, are
    /// applied together: the entity moves once, or is created, straight into the table the run ends in, then the
    /// added values are copied there in record order. The result is that of applying them one by one, without the
    /// row moves through the tables in between. A run holding a removal an observer observes is applied one by one,
    /// so the observer captures the values as they are at that removal.
    ///
    /// @throws IllegalStateException if a provisional operand does not resolve: see [#resolve(long)]
    void apply() {
        // The memo's operations are those of this apply's arrays.
        memoSource = null;
        var i = 0;
        while (i < count) {
            var op = codes[i] & OP_MASK;
            if (op == ACTIVATE || op == DEACTIVATE) {
                requireNonNull(switches[slots[i]]).set(op == ACTIVATE);
                i++;
                continue;
            }
            var operand = operands[i];
            var end = i + 1;
            if (op != DESTROY) {
                while (end < count && (codes[end] & OP_MASK) >= ADD && operands[end] == operand) {
                    end++;
                }
            }
            if (op == CREATE) {
                createInto(i + 1, end);
            } else if (op == SPAWN) {
                spawnInto(i, i + 1, end);
            } else {
                // Nothing in a run changes how its one operand resolves, so a run throws before it changes anything
                // or not at all.
                var entity = resolve(operand);
                if (world.isAliveEntity(entity)) {
                    if (op == DESTROY) {
                        world.destroyEntity(entity);
                    } else {
                        change(entity, i, end);
                    }
                }
            }
            i = end;
        }
    }

    // Creates an entity in the table the adds and removes of [from, to) take it to, then copies their values; or, when
    // the run holds an observed removal or a relationship add whose target is dead, creates it empty and applies them
    // one by one, so each removal captures the values as they are at that operation and each dead target applies its
    // policy. The run's entity references are resolved before the entity is created, but those naming the entity
    // itself, resolved right after.
    private void createInto(int from, int to) {
        var own = operands[from - 1];
        var references = remap(from, to, own);
        if ((references & DEAD) != 0 || observedRemoval(from, to)) {
            var entity = world.createEntity(world.tables().root());
            resolved[applied++] = entity;
            if ((references & OWN) != 0) {
                remapOwn(from, to, own, entity);
            }
            oneByOne(entity, from, to);
            return;
        }
        var table = target(world.tables().root(), from, to);
        var entity = world.createEntity(table);
        resolved[applied++] = entity;
        if ((references & OWN) != 0) {
            remapOwn(from, to, own, entity);
        }
        var row = world.rowOf(entity);
        copyAdded(table, row, from);
        if ((references & RELATION) != 0) {
            collectRelations(null, 0, from, to);
            relinkRun(entity, table, row);
        }
        stampAdded(null, table, row, from, to);
        recordAdded(null, table, entity, from, to);
    }

    // Spawns the entity of the spawn at `at` in the table the adds and removes of [from, to) take the template's table
    // to, copies the template's row there, then the run's values; or, when the template has a dead relationship
    // target, or the run holds an observed removal or a relationship add whose target is dead, spawns it by the
    // template's policies and applies the run one by one. A spawn with no run is a plain spawn. Every component the
    // entity ends with is a fresh add: whether the template or the run gave it, its stamps are the counter's.
    private void spawnInto(int at, int from, int to) {
        var state = requireNonNull(spawns[slots[at]]);
        if (from == to) {
            resolved[applied++] = world.spawnAt(state);
            return;
        }
        var own = operands[at];
        var references = remap(from, to, own);
        if ((references & DEAD) != 0 || !state.targetsAlive() || observedRemoval(from, to)) {
            var entity = world.spawnAt(state);
            resolved[applied++] = entity;
            if ((references & OWN) != 0) {
                remapOwn(from, to, own, entity);
            }
            if (world.isAliveEntity(entity)) {
                oneByOne(entity, from, to);
            }
            return;
        }
        var template = state.target();
        var table = target(template, from, to);
        var entity = world.createEntity(table);
        resolved[applied++] = entity;
        if ((references & OWN) != 0) {
            remapOwn(from, to, own, entity);
        }
        var row = world.rowOf(entity);
        if (table == template) {
            table.copyRow(row, state.row(), 0);
        } else {
            state.row().moveRow(0, table, row);
        }
        copyAdded(table, row, from);
        world.spawned(entity, table, row, state);
        addedBeyond(state.row(), entity, table, row, from, to);
    }

    // The run's adds of components the template lacks, each once: stamped, linked and recorded as fresh adds.
    // spawned() handled the template's, a relationship the run overwrote included, linked under the target the row
    // now holds.
    private void addedBeyond(Table templateRow, long entity, Table table, int row, int from, int to) {
        for (var i = from; i < to; i++) {
            var component = codes[i] >>> OP_BITS;
            if ((codes[i] & OP_MASK) == ADD
                    && table.contains(component)
                    && !templateRow.contains(component)
                    && firstAdd(component, from, i)) {
                world.stampAdd(table, row, component, true);
                if (world.relationTarget(component) >= 0) {
                    world.relink(component, entity, false, 0L, world.target(table, row, component));
                }
                world.added(component, entity);
            }
        }
    }

    // Whether the add at `at` is the run's first add of its component.
    private boolean firstAdd(int component, int from, int at) {
        for (var k = from; k < at; k++) {
            if (codes[k] >>> OP_BITS == component && (codes[k] & OP_MASK) == ADD) {
                return false;
            }
        }
        return true;
    }

    // Applies the adds and removes of [from, to) to a live entity, its entity references resolved first.
    private void change(long entity, int from, int to) {
        var references = remap(from, to, 0L);
        var source = world.tableOf(entity);
        if ((references & DEAD) != 0 || observedRemoval(from, to)) {
            oneByOne(entity, from, to);
            return;
        }
        var target = target(source, from, to);
        if (target == source) {
            // Overwrites only, or a run that leaves the table and comes back: one by one, so the entity's row ends
            // where those moves put it.
            oneByOne(entity, from, to);
            return;
        }
        if ((references & RELATION) != 0) {
            collectRelations(source, world.rowOf(entity), from, to);
        }
        world.moveEntity(entity, source, target);
        var row = world.rowOf(entity);
        copyAdded(target, row, from);
        if ((references & RELATION) != 0) {
            relinkRun(entity, target, row);
        }
        stampAdded(source, target, row, from, to);
        recordAdded(source, target, entity, from, to);
    }

    // Resolves the provisional entity references of the values added in [from, to), in the buffer's tables, through
    // resolve(long): all but those equal to `own`, the provisional handle of the entity a creation run creates (0L
    // for a run on an existing entity). Returns RELATION if the run adds or removes a relationship, OWN if a
    // reference names `own`, and DEAD if a relationship add's target, `own` aside, is not alive.
    private int remap(int from, int to, long own) {
        var flags = 0;
        for (var i = from; i < to; i++) {
            var component = codes[i] >>> OP_BITS;
            // A relationship's target is one of its reference columns, so a component without any is no relationship.
            var columns = world.referenceColumns(component);
            if (columns == null) {
                continue;
            }
            var target = world.relationTarget(component);
            if (target >= 0) {
                flags |= RELATION;
            }
            if ((codes[i] & OP_MASK) == ADD) {
                flags |= remapAdd(component, slots[i], columns, target, own);
            }
        }
        return flags;
    }

    // Resolves the references of one added value; returns OWN and DEAD as remap(int, int, long) does.
    private int remapAdd(int component, int slot, int[] columns, int target, long own) {
        var flags = 0;
        var table = table(component);
        var first = table.column(component);
        for (var column : columns) {
            var cells = table.longs(first + column);
            var reference = cells[slot];
            if (own < 0L && reference == own) {
                flags |= OWN;
            } else if (reference < 0L) {
                cells[slot] = resolve(reference);
            }
        }
        if (target >= 0) {
            var value = table.longs(first + target)[slot];
            if (!(own < 0L && value == own) && !world.isAliveEntity(value)) {
                flags |= DEAD;
            }
        }
        return flags;
    }

    // Replaces the references to the entity a creation run creates by its real handle.
    private void remapOwn(int from, int to, long own, long entity) {
        for (var i = from; i < to; i++) {
            var component = codes[i] >>> OP_BITS;
            var columns = world.referenceColumns(component);
            if (columns == null || (codes[i] & OP_MASK) != ADD) {
                continue;
            }
            var table = table(component);
            var first = table.column(component);
            for (var column : columns) {
                var cells = table.longs(first + column);
                if (cells[slots[i]] == own) {
                    cells[slots[i]] = entity;
                }
            }
        }
    }

    // Collects the relationships a run touches, each once, with the entity's state before the run: whether its row
    // in `source` (null for a creation) held each, and its target there.
    private void collectRelations(@Nullable Table source, int row, int from, int to) {
        relationCount = 0;
        for (var i = from; i < to; i++) {
            var component = codes[i] >>> OP_BITS;
            if (world.relationTarget(component) < 0 || touched(component)) {
                continue;
            }
            if (relationCount == relationComponents.length) {
                relationComponents = Arrays.copyOf(relationComponents, 2 * relationCount);
                relationTargets = Arrays.copyOf(relationTargets, 2 * relationCount);
            }
            if (source != null && source.contains(component)) {
                relationComponents[relationCount] = component;
                relationTargets[relationCount] = world.target(source, row, component);
            } else {
                relationComponents[relationCount] = ~component;
                relationTargets[relationCount] = 0L;
            }
            relationCount++;
        }
    }

    private boolean touched(int component) {
        for (var k = 0; k < relationCount; k++) {
            var touched = relationComponents[k];
            if ((touched < 0 ? ~touched : touched) == component) {
                return true;
            }
        }
        return false;
    }

    // Relinks the relationships collectRelations found, from the entity's row after the run.
    private void relinkRun(long entity, Table table, int row) {
        for (var k = 0; k < relationCount; k++) {
            var touched = relationComponents[k];
            var had = touched >= 0;
            var component = had ? touched : ~touched;
            if (table.contains(component)) {
                world.relink(component, entity, had, relationTargets[k], world.target(table, row, component));
            } else if (had) {
                world.unlink(component, entity, relationTargets[k]);
            }
        }
    }

    // Stamps the adds of [from, to) that the target holds, each as applied one by one would: a fresh add when the
    // entity lacked the component just before it (the source lacked it, or the run removed it), an overwrite
    // otherwise. A later overwrite keeps an earlier fresh add's added stamp.
    private void stampAdded(@Nullable Table source, Table target, int row, int from, int to) {
        if (!target.tracksAny()) {
            return;
        }
        for (var i = from; i < to; i++) {
            var component = codes[i] >>> OP_BITS;
            if ((codes[i] & OP_MASK) == ADD && target.contains(component)) {
                world.stampAdd(target, row, component, absentBefore(source, component, from, i));
            }
        }
    }

    // Applies the adds and removes of [from, to) to a live entity one by one, each through the world's own path. A
    // relationship add whose target is dead applies the relationship's policy: REMOVE drops it and removes the
    // relationship the entity has, DESTROY_SOURCE destroys the entity and skips the rest of the run, NONE stores the
    // value unlinked.
    private void oneByOne(long entity, int from, int to) {
        for (var i = from; i < to; i++) {
            var component = codes[i] >>> OP_BITS;
            if ((codes[i] & OP_MASK) != ADD) {
                world.removeComponent(entity, component);
                continue;
            }
            var table = table(component);
            var target = world.relationTarget(component);
            if (target >= 0 && !world.isAliveEntity(table.longs(table.column(component) + target)[slots[i]])) {
                var policy = world.policy(component);
                if (policy == OnTargetDestroyed.DESTROY_SOURCE) {
                    world.destroyEntity(entity);
                    return;
                }
                if (policy == OnTargetDestroyed.REMOVE) {
                    world.removeComponent(entity, component);
                    continue;
                }
            }
            world.addFrom(entity, component, table, slots[i]);
        }
    }

    // Whether a removal in [from, to) is observed: such a run is applied one by one. With no removal observer, one
    // test.
    private boolean observedRemoval(int from, int to) {
        var observers = world.observers();
        if (observers == null || !observers.anyRemoveObserved()) {
            return false;
        }
        for (var i = from; i < to; i++) {
            if ((codes[i] & OP_MASK) == REMOVE && observers.removeObserved(codes[i] >>> OP_BITS)) {
                return true;
            }
        }
        return false;
    }

    // Records the addition events of a run applied as one move: an add the target holds, of a component the entity
    // lacked just before it, as Milestone 7's stamping decides. With no addition observer, one test.
    private void recordAdded(@Nullable Table source, Table target, long entity, int from, int to) {
        var observers = world.observers();
        if (observers == null || !observers.anyAddObserved()) {
            return;
        }
        for (var i = from; i < to; i++) {
            var component = codes[i] >>> OP_BITS;
            if ((codes[i] & OP_MASK) == ADD
                    && observers.addObserved(component)
                    && target.contains(component)
                    && absentBefore(source, component, from, i)) {
                observers.added(component, entity);
            }
        }
    }

    // Whether the entity lacked a component just before the operation at `at`, within the run starting at `from`.
    private boolean absentBefore(@Nullable Table source, int component, int from, int at) {
        for (var k = at - 1; k >= from; k--) {
            if (codes[k] >>> OP_BITS == component) {
                return (codes[k] & OP_MASK) == REMOVE;
            }
        }
        return source == null || !source.contains(component);
    }

    // The table reached from `source` through the adds and removes of [from, to); looks it up and plans the copies
    // of the added values there, unless the memo holds the same run.
    private Table target(Table source, int from, int to) {
        var length = to - from;
        if (source != memoSource || length != memoLength || !sameOperations(from, memoFrom, length)) {
            lookUp(source, from, to);
        }
        return requireNonNull(memoTarget);
    }

    private boolean sameOperations(int from, int other, int length) {
        for (var k = 0; k < length; k++) {
            if (codes[from + k] != codes[other + k]) {
                return false;
            }
        }
        return true;
    }

    // One transition per operation as when they apply one by one, so the same tables exist afterwards, created in
    // the same order; then one copy per cell of each add whose component the target holds, in record order, so the
    // last add of a component gives its value.
    private void lookUp(Table source, int from, int to) {
        var table = source;
        var tables = world.tables();
        for (var i = from; i < to; i++) {
            var component = codes[i] >>> OP_BITS;
            if ((codes[i] & OP_MASK) == ADD) {
                if (!table.contains(component)) {
                    table = tables.withComponent(table, component);
                }
            } else if (table.contains(component)) {
                table = tables.withoutComponent(table, component);
            }
        }
        var descriptors = world.descriptors();
        copies = 0;
        for (var i = from; i < to; i++) {
            var component = codes[i] >>> OP_BITS;
            var column = table.column(component);
            if ((codes[i] & OP_MASK) == ADD && column >= 0) {
                var cells = descriptors[component].columnCount();
                if (copies + cells > copyColumns.length) {
                    growCopies(copies + cells);
                }
                for (var c = 0; c < cells; c++) {
                    copyOffsets[copies] = i - from;
                    copySources[copies] = table(component);
                    copySourceColumns[copies] = c;
                    copyColumns[copies] = column + c;
                    copies++;
                }
            }
        }
        memoSource = source;
        memoTarget = table;
        memoFrom = from;
        memoLength = to - from;
    }

    private void growCopies(int needed) {
        var capacity = Math.max(needed, 2 * copyColumns.length);
        copyOffsets = Arrays.copyOf(copyOffsets, capacity);
        copySources = Arrays.copyOf(copySources, capacity);
        copySourceColumns = Arrays.copyOf(copySourceColumns, capacity);
        copyColumns = Arrays.copyOf(copyColumns, capacity);
    }

    // Copies the added values of the run starting at `from`, the memo's run, into a row of its target.
    private void copyAdded(Table target, int row, int from) {
        for (var k = 0; k < copies; k++) {
            target.copyCell(
                    row,
                    copyColumns[k],
                    requireNonNull(copySources[k]),
                    slots[from + copyOffsets[k]],
                    copySourceColumns[k]);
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

    /// Empties the buffer after an observer pass applied it, keeping its range, resolution array and apply position:
    /// the handles it created stay valid in later passes of the same flush, which ends by resetting it.
    void drain() {
        count = 0;
        clearRecords();
    }

    // Returns false if a fresh id was needed and none is left.
    private boolean close() {
        applied = 0;
        if (count == 0 && nextSequence == rangeStart) {
            return true;
        }
        count = 0;
        clearRecords();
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

    private void clearRecords() {
        Arrays.fill(switches, 0, switchCount, null);
        switchCount = 0;
        Arrays.fill(spawns, 0, spawnCount, null);
        spawnCount = 0;
        for (var table : tables) {
            if (table != null && table.size() != 0) {
                table.clear();
            }
        }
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
        return limit;
    }

    /// Returns the real handle of a creation of the range the last apply resolved, by its offset in that range;
    /// for tests.
    long resolvedHandle(int offset) {
        return resolved[offset];
    }

    /// Returns the template of the spawn recorded at an index of the side array, or `null` once the buffer cleared
    /// it; for tests.
    @Nullable
    TemplateState spawnState(int index) {
        return spawns[index];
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
            throw new IllegalStateException(notRecording);
        }
    }

    /// Checks a provisional handle: it must be in the current range of the buffer that issued it.
    ///
    /// @throws IllegalArgumentException if the handle is stale, or was never issued
    void checkProvisional(long handle) {
        // The buffer's own handles, the common operand, skip the lookup: its current id maps to itself.
        var bufferId = bufferId(handle);
        var owner = bufferId == id ? this : ids.get(bufferId);
        if (owner == null
                || Long.compareUnsigned(
                                (handle & SEQUENCE_MASK) - owner.rangeStart, owner.nextSequence - owner.rangeStart)
                        >= 0) {
            throw new IllegalArgumentException("Provisional handle " + handle
                    + " is stale: it is valid only until its buffer is applied or discarded");
        }
    }

    private void checkOperand(long entity) {
        if (entity < 0) {
            checkProvisional(entity);
        } else if (!world.isAliveEntity(entity)) {
            throw new IllegalArgumentException("Entity " + entity + " is not alive");
        }
    }

    private void append(int code, long operand, int slot) {
        if (count == limit) {
            growOperations(grown(limit, volume == null ? 0 : volume.operations()));
        }
        codes[count] = code;
        operands[count] = operand;
        slots[count] = slot;
        count++;
    }

    // A full array grows to double its capacity, or to the volume of the chunk buffers of its system if larger.
    private static int grown(int capacity, int volume) {
        return Math.max(capacity * 2, volume);
    }

    private void growOperations(int capacity) {
        limit = capacity;
        codes = Arrays.copyOf(codes, capacity + ints());
        operands = Arrays.copyOf(operands, capacity + longs());
        slots = Arrays.copyOf(slots, capacity + ints());
    }

    private void growSwitches(int capacity) {
        switchLimit = capacity;
        switches = Arrays.copyOf(switches, capacity + references());
    }

    private void growSpawns(int capacity) {
        spawnLimit = capacity;
        spawns = Arrays.copyOf(spawns, capacity + references());
    }

    private Table newTable(int componentId, int capacity) {
        var table = new Table(0, world.descriptors(), new int[] {componentId}, capacity, reserved ? RESERVE_ROWS : 0);
        tables[componentId] = table;
        return table;
    }

    /// Grows the buffer to hold a volume without growing while it records: a chunk buffer, to its system's largest
    /// volume in one tick. Never shrinks it.
    void ensureCapacity(ChunkVolume volume) {
        if (volume.operations() > limit) {
            growOperations(volume.operations());
        }
        if (volume.switches() > switchLimit) {
            growSwitches(volume.switches());
        }
        if (volume.spawns() > spawnLimit) {
            growSpawns(volume.spawns());
        }
        if (volume.operations() > resolved.length) {
            resolved = Arrays.copyOf(resolved, volume.operations());
        }
        var rows = volume.rows();
        for (var component = 0; component < rows.length; component++) {
            if (rows[component] != 0) {
                var table = tables[component];
                if (table == null) {
                    newTable(component, rows[component]);
                } else {
                    table.ensureCapacity(rows[component]);
                }
            }
        }
    }

    /// Adds what the buffer holds to a volume: its operations, activations, spawns and recorded values per component.
    void addTo(ChunkVolume volume) {
        volume.add(count, switchCount, spawnCount);
        for (var component = 0; component < tables.length; component++) {
            var table = tables[component];
            if (table != null && table.size() != 0) {
                volume.addRows(component, table.size());
            }
        }
    }

    private static int bufferId(long provisional) {
        return (int) (provisional >>> Integer.SIZE) & Integer.MAX_VALUE;
    }
}
