package be.imgn.ecs.internal;

import be.imgn.ecs.spi.EventBatch;
import be.imgn.ecs.spi.GeneratedObserver;
import be.imgn.ecs.spi.ObserverEvent;
import be.imgn.ecs.spi.ObserverInfo;
import be.imgn.ecs.spi.Table;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.StringJoiner;
import org.jspecify.annotations.Nullable;

/// The observers of an engine, and the events of the round being applied.
///
/// A round applies one buffer, or one structural `World` or `Store` call between ticks; the world's hooks record its
/// events here, then [#round()] dispatches them: removals, destructions, creations, then additions, and the observers
/// of one event in their order, host binary name then declaration index. Removals and destructions capture the values
/// their observers read into side tables before the entity loses them; additions and creations record handles, which
/// are resolved against the current state at dispatch.
///
/// Every array here grows by doubling and keeps its capacity, so a round allocates nothing in steady state.
final class Observers implements TableListener {

    /// The bound on the passes of one flush: each pass applies the observers' buffers holding records.
    static final int MAX_PASSES = 1_000;

    private static final int INITIAL_CAPACITY = 16;
    // Side tables are never registered with the world: their id is outside its range.
    private static final int SIDE_TABLE_ID = Integer.MAX_VALUE;

    private final WorldImpl world;
    private final GeneratedObserver[] observers;
    // Each observer's buffer, in observer order; null for an observer without Commands or Store parameter.
    private final @Nullable CommandBuffer[] buffers;
    private final AspectMasks[] masks;

    // The observers of each event, as indices into observers, in observer order; for additions and removals, the
    // observed component of each.
    private final int[] removeObservers;
    private final int[] removeComponents;
    private final int[] destroyObservers;
    private final int[] createObservers;
    private final int[] addObservers;
    private final int[] addComponents;

    // Indexed by component id: whether its additions, or its removals, are observed.
    private final boolean[] addObserved;
    private final boolean[] removeObserved;
    // The components whose removals are observed, ascending.
    private final int[] observedRemovals;
    private final boolean anyAddObserved;
    private final boolean anyRemoveObserved;
    private final boolean createObserved;
    // Indexed by table id: whether destroying one of its entities is observed, by a destruction observer or by a
    // removal observer of one of its components.
    private boolean[] destroyHooks = new boolean[INITIAL_CAPACITY];
    // Indexed by table id: whether a creation observer matches it.
    private boolean[] createHooks = new boolean[INITIAL_CAPACITY];

    // The side tables of the removal events: one per observed component, and one for destructions.
    private final @Nullable Capture[] removeCaptures;
    private final @Nullable Capture destroyCapture;
    // The additions recorded this round, per observed component, and the creations.
    private final @Nullable Recorded[] additions;
    private final Recorded creations = new Recorded();

    private boolean pending;
    // Whether a round dispatched events since the last reset: only then can an observer's buffer hold commands, so
    // a flush with no event skips the passes and the resets, whatever the number of observers.
    private boolean dispatched;
    private int round = 1;

    /// Builds the observers of an engine and their side tables, once every component they track is tracked.
    ///
    /// @param world the world
    /// @param observers the observers, sorted by host binary name then declaration index
    /// @param buffers each observer's buffer, in the same order
    /// @throws IllegalStateException if an observer uses a component the world has no descriptor for
    /// @throws IllegalArgumentException if an observer's aspect can never match
    Observers(WorldImpl world, GeneratedObserver[] observers, @Nullable CommandBuffer[] buffers) {
        this.world = world;
        this.observers = observers.clone();
        this.buffers = buffers.clone();
        var events = new Events(world, observers);
        masks = events.masks;
        addObserved = events.addObserved;
        removeObserved = events.removeObserved;
        removeObservers = indices(events.removes);
        removeComponents = indices(events.removeComponents);
        destroyObservers = indices(events.destroys);
        createObservers = indices(events.creates);
        addObservers = indices(events.adds);
        addComponents = indices(events.addComponents);
        createObserved = !events.creates.isEmpty();
        anyAddObserved = !events.adds.isEmpty();
        var components = world.componentCount();
        removeCaptures = new Capture[components];
        var removals = new ArrayList<Integer>();
        for (var id = 0; id < components; id++) {
            var bits = events.captured[id];
            if (bits != null) {
                removeCaptures[id] = new Capture(world, bits);
                removals.add(id);
            }
        }
        observedRemovals = indices(removals);
        anyRemoveObserved = observedRemovals.length != 0;
        destroyCapture = events.destroys.isEmpty() ? null : new Capture(world, events.destroyCaptured);
        additions = new Recorded[components];
        for (var id = 0; id < components; id++) {
            if (addObserved[id]) {
                additions[id] = new Recorded();
            }
        }
    }

    private static int[] indices(List<Integer> list) {
        return list.stream().mapToInt(Integer::intValue).toArray();
    }

    @Override
    public void tableCreated(Table table) {
        var id = table.id();
        for (var o = 0; o < observers.length; o++) {
            observers[o].match(id, masks[o].matches(table));
        }
        if (id >= destroyHooks.length) {
            destroyHooks = Arrays.copyOf(destroyHooks, Math.max(2 * destroyHooks.length, id + 1));
            createHooks = Arrays.copyOf(createHooks, destroyHooks.length);
        }
        var hook = destroyCapture != null;
        for (var component : observedRemovals) {
            hook |= table.contains(component);
        }
        destroyHooks[id] = hook;
        var creates = false;
        for (var o : createObservers) {
            creates |= masks[o].matches(table);
        }
        createHooks[id] = creates;
    }

    /// Starts tracking a component in the side tables capturing it; the world calls it when it starts tracking one.
    void track(int componentId, int fill) {
        for (var capture : removeCaptures) {
            if (capture != null) {
                capture.track(componentId, fill);
            }
        }
        if (destroyCapture != null) {
            destroyCapture.track(componentId, fill);
        }
    }

    /// Raises every observer's last start to a floor, for the world's clamp.
    void clampStarts(int floor) {
        for (var observer : observers) {
            observer.clampStart(floor);
        }
    }

    /// Tells whether an addition of a component is observed.
    boolean addObserved(int componentId) {
        return addObserved[componentId];
    }

    /// Tells whether a removal of a component is observed.
    boolean removeObserved(int componentId) {
        return removeObserved[componentId];
    }

    /// Tells whether the addition of some component is observed.
    boolean anyAddObserved() {
        return anyAddObserved;
    }

    /// Tells whether the removal of some component is observed.
    boolean anyRemoveObserved() {
        return anyRemoveObserved;
    }

    /// Records a creation, if creations are observed.
    void created(long entity) {
        if (createObserved) {
            creations.add(entity);
            pending = true;
        }
    }

    /// Whether a creation observer matches a table: an entity created straight into it, as a load creates its
    /// entities, needs no creation record otherwise.
    boolean createObservedIn(int tableId) {
        return createHooks[tableId];
    }

    /// Records an addition of an observed component to an entity that did not hold it; at most once per entity,
    /// component and round.
    void added(int componentId, long entity) {
        var recorded = additions[componentId];
        if (recorded != null && recorded.addOnce(entity, round)) {
            pending = true;
        }
    }

    /// Captures an entity's values before it loses an observed component.
    void removing(int componentId, long entity, Table table, int row) {
        var capture = removeCaptures[componentId];
        if (capture != null) {
            capture.capture(entity, table, row);
            pending = true;
        }
    }

    /// Captures an entity's values before it is destroyed, if that is observed: a removal of each of its observed
    /// components, then its destruction.
    void destroying(long entity, Table table, int row) {
        if (!destroyHooks[table.id()]) {
            return;
        }
        for (var component : observedRemovals) {
            if (table.contains(component)) {
                removing(component, entity, table, row);
            }
        }
        if (destroyCapture != null) {
            destroyCapture.capture(entity, table, row);
            pending = true;
        }
    }

    /// Tells whether the round being applied recorded an event.
    boolean pending() {
        return pending;
    }

    /// Dispatches the events of the round just applied, in event order, then clears them. Nothing happens if the
    /// round recorded none.
    void round() {
        if (!pending) {
            return;
        }
        dispatched = true;
        for (var k = 0; k < removeObservers.length; k++) {
            dispatch(removeObservers[k], requireCapture(removeCaptures[removeComponents[k]]).batch);
        }
        var destroyed = destroyCapture;
        if (destroyed != null) {
            for (var o : destroyObservers) {
                dispatch(o, destroyed.batch);
            }
        }
        if (creations.count != 0) {
            creations.resolve(world, -1);
            for (var o : createObservers) {
                dispatch(o, creations.batch);
            }
        }
        for (var k = 0; k < addObservers.length; k++) {
            var recorded = requireRecorded(additions[addComponents[k]]);
            if (recorded.count != 0) {
                // Resolved once per round, shared by every observer of the component.
                if (recorded.resolvedRound != round) {
                    recorded.resolve(world, addComponents[k]);
                    recorded.resolvedRound = round;
                }
                dispatch(addObservers[k], recorded.batch);
            }
        }
        clear();
    }

    private static Capture requireCapture(@Nullable Capture capture) {
        if (capture == null) {
            throw new IllegalStateException("A removal observer has no side table");
        }
        return capture;
    }

    private static Recorded requireRecorded(@Nullable Recorded recorded) {
        if (recorded == null) {
            throw new IllegalStateException("An addition observer has no record of additions");
        }
        return recorded;
    }

    // One dispatch: the observer's buffer records and the guard holds while it runs, also when it throws.
    private void dispatch(int o, EventBatch batch) {
        if (batch.size() == 0) {
            return;
        }
        var buffer = buffers[o];
        world.enterObserver();
        if (buffer != null) {
            buffer.recording(true);
        }
        try {
            observers[o].dispatch(batch);
        } finally {
            if (buffer != null) {
                buffer.recording(false);
            }
            world.exitObserver();
        }
    }

    /// Applies the observers' buffers holding records, in observer order, each as a round followed by its dispatch,
    /// pass after pass until a pass applies none. A buffer applied keeps its range open, so handles it created
    /// resolve in later passes.
    ///
    /// @throws IllegalStateException if more than [#MAX_PASSES] passes would be needed, or if a provisional handle
    /// does not resolve
    void passes() {
        if (!dispatched) {
            return;
        }
        for (var pass = 0; ; pass++) {
            var applied = false;
            for (var o = 0; o < observers.length; o++) {
                var buffer = buffers[o];
                if (buffer != null && buffer.size() != 0) {
                    if (pass == MAX_PASSES) {
                        throw new IllegalStateException("The observers' cascade exceeds " + MAX_PASSES
                                + " passes in one flush; the last pass applied the commands of " + holders());
                    }
                    buffer.apply();
                    buffer.drain();
                    round();
                    applied = true;
                }
            }
            if (!applied) {
                return;
            }
        }
    }

    private String holders() {
        var names = new StringJoiner(", ");
        for (var o = 0; o < observers.length; o++) {
            var buffer = buffers[o];
            if (buffer != null && buffer.size() != 0) {
                names.add(observers[o].info().toString());
            }
        }
        return names.toString();
    }

    /// Closes the ranges of the observers' buffers, once a flush's last pass ended.
    void reset() {
        if (!dispatched) {
            return;
        }
        dispatched = false;
        for (var buffer : buffers) {
            if (buffer != null) {
                buffer.reset();
            }
        }
    }

    /// Discards everything of a failed flush or call: the pending events, the observers' buffers and the guard.
    void fail() {
        clear();
        dispatched = false;
        for (var buffer : buffers) {
            if (buffer != null) {
                buffer.recording(false);
                buffer.discard();
            }
        }
        world.resetObservers();
    }

    private void clear() {
        for (var capture : removeCaptures) {
            if (capture != null) {
                capture.clear();
            }
        }
        if (destroyCapture != null) {
            destroyCapture.clear();
        }
        for (var recorded : additions) {
            if (recorded != null) {
                recorded.count = 0;
                recorded.batch.clear();
            }
        }
        creations.count = 0;
        creations.batch.clear();
        pending = false;
        round++;
    }

    /// Returns the side table capturing a component's removals, or destructions for `-1`; for tests.
    @Nullable
    Table sideTable(int componentId) {
        var capture = componentId < 0 ? destroyCapture : removeCaptures[componentId];
        return capture == null ? null : capture.table;
    }

    // The observers of each event, by index in observer order, the components they observe and capture, and their
    // aspects' masks, read from their metadata at engine build.
    private static final class Events {
        private final WorldImpl world;
        private final AspectMasks[] masks;
        private final boolean[] addObserved;
        private final boolean[] removeObserved;
        private final List<Integer> removes = new ArrayList<>();
        private final List<Integer> removeComponents = new ArrayList<>();
        private final List<Integer> destroys = new ArrayList<>();
        private final List<Integer> creates = new ArrayList<>();
        private final List<Integer> adds = new ArrayList<>();
        private final List<Integer> addComponents = new ArrayList<>();
        // Per observed removal component, and for destructions, the union of the captured components.
        private final @Nullable BitSet[] captured;
        private final BitSet destroyCaptured;

        Events(WorldImpl world, GeneratedObserver[] observers) {
            this.world = world;
            var components = world.componentCount();
            masks = new AspectMasks[observers.length];
            addObserved = new boolean[components];
            removeObserved = new boolean[components];
            captured = new BitSet[components];
            destroyCaptured = new BitSet(components);
            for (var o = 0; o < observers.length; o++) {
                var info = observers[o].info();
                var name = info.toString();
                for (var names : List.of(info.components(), info.all(), info.none(), info.any(), info.captured())) {
                    for (var component : names) {
                        id(name, component);
                    }
                }
                masks[o] = world.masks(name, info.all(), info.none(), info.any(), false);
                add(o, info);
            }
        }

        private void add(int o, ObserverInfo info) {
            var event = info.event();
            if (event == ObserverEvent.CREATE) {
                creates.add(o);
            } else if (event == ObserverEvent.DESTROY) {
                destroys.add(o);
                capture(destroyCaptured, info);
            } else {
                var observed = info.observed();
                if (observed == null) {
                    throw new IllegalStateException("Observer " + info + " has no observed component");
                }
                var id = id(info.toString(), observed);
                if (event == ObserverEvent.ADD) {
                    addObserved[id] = true;
                    adds.add(o);
                    addComponents.add(id);
                } else {
                    removeObserved[id] = true;
                    removes.add(o);
                    removeComponents.add(id);
                    var bits = captured[id];
                    if (bits == null) {
                        bits = new BitSet(addObserved.length);
                        captured[id] = bits;
                    }
                    capture(bits, info);
                }
            }
        }

        private void capture(BitSet bits, ObserverInfo info) {
            for (var component : info.captured()) {
                bits.set(world.componentId(component));
            }
        }

        private int id(String observer, String component) {
            var id = world.componentId(component);
            if (id < 0) {
                throw new IllegalStateException("Observer " + observer + " uses component " + component
                        + ", which has no descriptor: compile it with ecs-processor");
            }
            return id;
        }
    }

    // A removal event's side table: the union of the components its observers read, the stamps of those the world
    // tracks, and the batch pointing at its rows.
    private static final class Capture {
        private final Table table;
        private final int[] components;
        private final EventBatch batch = new EventBatch();

        Capture(WorldImpl world, BitSet components) {
            this.components = components.stream().toArray();
            table = new Table(SIDE_TABLE_ID, world.descriptors(), this.components, INITIAL_CAPACITY);
            var counter = world.counter();
            for (var component : this.components) {
                if (world.tracked(component)) {
                    table.track(component, counter);
                }
            }
        }

        void track(int componentId, int fill) {
            if (table.contains(componentId)) {
                table.track(componentId, fill);
            }
        }

        // One cell per captured column the source holds, with its stamps; the others stay as they are, and the
        // observers' presence locals, read from the source, skip them.
        void capture(long entity, Table source, int row) {
            var captured = table.append(entity);
            for (var component : components) {
                if (source.contains(component)) {
                    table.copyComponent(component, captured, source, row);
                    copyStamps(component, captured, source, row);
                }
            }
            batch.add(entity, source, table, captured);
        }

        private void copyStamps(int component, int captured, Table source, int row) {
            var added = table.addedStamps(component);
            var sourceAdded = source.addedStamps(component);
            if (added == null || sourceAdded == null) {
                return;
            }
            added[captured] = sourceAdded[row];
            var changed = table.changedStamps(component);
            var sourceChanged = source.changedStamps(component);
            if (changed != null && sourceChanged != null) {
                changed[captured] = sourceChanged[row];
            }
        }

        void clear() {
            if (table.size() != 0) {
                table.clear();
            }
            batch.clear();
        }
    }

    // The handles recorded for one event this round, and the batch they resolve into at dispatch; for additions,
    // deduplicated by full handle per round through arrays indexed by entity index.
    private static final class Recorded {
        private final EventBatch batch = new EventBatch();
        private int resolvedRound;
        private long[] handles = new long[INITIAL_CAPACITY];
        private int count;
        private int[] rounds = new int[INITIAL_CAPACITY];
        private long[] lastHandles = new long[INITIAL_CAPACITY];

        void add(long entity) {
            if (count == handles.length) {
                handles = Arrays.copyOf(handles, 2 * count);
            }
            handles[count++] = entity;
        }

        // Records an entity unless it was recorded this round already.
        boolean addOnce(long entity, int round) {
            var index = EntityRecords.index(entity);
            if (index >= rounds.length) {
                var capacity = Math.max(2 * rounds.length, index + 1);
                rounds = Arrays.copyOf(rounds, capacity);
                lastHandles = Arrays.copyOf(lastHandles, capacity);
            }
            if (rounds[index] == round && lastHandles[index] == entity) {
                return false;
            }
            rounds[index] = round;
            lastHandles[index] = entity;
            add(entity);
            return true;
        }

        // The entities still alive, and still holding the component unless it is -1, in their current rows.
        void resolve(WorldImpl world, int componentId) {
            batch.clear();
            var records = world.records();
            var tables = world.tables();
            for (var i = 0; i < count; i++) {
                var entity = handles[i];
                if (records.isAlive(entity)) {
                    var index = EntityRecords.index(entity);
                    var table = tables.get(records.table(index));
                    if (componentId < 0 || table.contains(componentId)) {
                        batch.add(entity, table, table, records.row(index));
                    }
                }
            }
        }
    }
}
