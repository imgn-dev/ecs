package be.imgn.ecs.internal;

import static be.imgn.gaia.core.base.Preconditions.checkState;
import static java.util.Objects.requireNonNull;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Commands;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.Query;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.Table;
import be.imgn.inject.ExposeAs;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/// The world: entity records, the tables and the component registry.
///
/// Building it registers every component and creates each one's default instance, so a component constructor that
/// throws fails the world, hence engine build, whether or not a system uses that component.
@Singleton
@ExposeAs({World.class, WorldImpl.class})
public final class WorldImpl implements World {

    private static final int SCRATCH_CAPACITY = 1;
    // The clamp runs every 2^30 advances and keeps stamps at most 2^29 advances old.
    private static final int CLAMP_PERIOD = 1 << 30;
    private static final int CLAMP_AGE = 1 << 29;
    private static final GeneratedSystem[] NO_SYSTEMS = {};

    private final ComponentRegistry registry;
    private final Tables tables;
    private final EntityRecords records = new EntityRecords();
    private final BufferIds bufferIds = new BufferIds();
    private final Flusher flusher;
    private final StoreSupportImpl support;
    // Indexed by component id, each created on first use.
    private final @Nullable Store<?>[] stores;
    private final @Nullable Table[] scratch;
    private final int cursorPoolDepth;
    // World.commands(), created on its first call: it records while a cursor opened between ticks is open, and is
    // applied when the last one returns.
    private final @Nullable CommandBuffer[] commands = new CommandBuffer[1];
    private boolean ticking;
    private int openCursors;
    // Indexed by component id: whether a system, a Query parameter or a world query observes its changes.
    private final boolean[] tracked;
    // The systems and world queries the clamp raises the last starts of.
    private GeneratedSystem[] systems = NO_SYSTEMS;
    private final List<QueryState> changeQueries = new ArrayList<>();
    private int lastClamp;
    // The engine's observers, set at engine build: until then, changes fire nothing.
    private @Nullable Observers observers;
    // The number of observers running, nested only through the hook of the tests: structural changes are refused
    // while it is positive.
    private int observerDepth;

    /// Creates a world over a set of components.
    ///
    /// @param components the components' descriptors
    /// @param config the engine configuration
    /// @throws IllegalArgumentException if two descriptors describe the same component
    @Inject
    public WorldImpl(Set<ComponentDescriptor> components, EngineConfig config) {
        cursorPoolDepth = config.cursorPoolDepth();
        registry = new ComponentRegistry(components);
        tables = new Tables(registry.descriptors());
        stores = new Store<?>[registry.size()];
        scratch = new Table[registry.size()];
        support = new StoreSupportImpl(this);
        flusher = new Flusher(this, support);
        tracked = new boolean[registry.size()];
        tables.listen(this::trackIn);
    }

    @Override
    public long create() {
        checkNotFrozen();
        startCall();
        var entity = createEntity();
        endCall();
        return entity;
    }

    @Override
    public void destroy(long entity) {
        checkNotFrozen();
        checkAlive(entity);
        startCall();
        destroyEntity(entity);
        endCall();
    }

    @Override
    public void add(long entity, Object component) {
        checkNotFrozen();
        requireNonNull(component, "component");
        var type = switch (registry.resolve(component.getClass())) {
            case ComponentType resolved -> resolved;
            case NotAComponent _ -> throw notAComponent(component.getClass());
            case AmbiguousComponent ambiguous ->
                throw new IllegalArgumentException(component.getClass().getName() + " is several components at once: "
                        + String.join(", ", ambiguous.components()));
        };
        checkAlive(entity);
        startCall();
        addValue(entity, type.id(), component);
        endCall();
    }

    @Override
    public void add(long entity, Class<?> component) {
        checkNotFrozen();
        requireNonNull(component, "component");
        var type = componentType(component);
        checkAlive(entity);
        startCall();
        addValue(entity, type.id(), type.defaultInstance());
        endCall();
    }

    @Override
    public void remove(long entity, Class<?> component) {
        checkNotFrozen();
        requireNonNull(component, "component");
        var type = componentType(component);
        checkAlive(entity);
        startCall();
        removeComponent(entity, type.id());
        endCall();
    }

    @Override
    public boolean has(long entity, Class<?> component) {
        requireNonNull(component, "component");
        return hasComponent(entity, componentType(component).id());
    }

    @Override
    public boolean isAlive(long entity) {
        checkNotProvisional(entity);
        return records.isAlive(entity);
    }

    @Override
    public int entityCount() {
        return records.alive();
    }

    @Override
    public <C> C newValue(Class<C> component) {
        requireNonNull(component, "component");
        return component.cast(componentType(component).descriptor().newValue());
    }

    @Override
    public <C> Store<C> store(Class<C> component) {
        checkNotObserving("World.store", "take the store as a Store parameter");
        checkState(!ticking, "World.store cannot be called during a tick; take the store as a system parameter");
        requireNonNull(component, "component");
        return worldStore(component);
    }

    @Override
    public Query query(Aspect aspect) {
        checkNotObserving("World.query", "take the query as a Query parameter");
        checkState(!ticking, "World.query cannot be called during a tick; take the query as a system parameter");
        requireNonNull(aspect, "aspect");
        var changed = groups(aspect.changedGroups(), true);
        var added = groups(aspect.addedGroups(), false);
        var required = ids(aspect.required());
        for (var group : changed) {
            for (var id : group) {
                required.set(id);
            }
        }
        for (var group : added) {
            for (var id : group) {
                required.set(id);
            }
        }
        var masks = AspectMasks.of(
                required,
                ids(aspect.excluded()),
                ids(aspect.alternatives()),
                this::componentName,
                registry.size(),
                true);
        var state = new QueryState(this, masks, false, cursorPoolDepth, changed, added);
        if (state.filtered()) {
            clampIfDue();
            trackAll(changed);
            trackAll(added);
            changeQueries.add(state);
            state.built(support.counter());
            advance();
        }
        tables.listen(state);
        return state.query();
    }

    // The ids of each group's components; a tag in a change group cannot change.
    private int[][] groups(List<Set<Class<?>>> groups, boolean changed) {
        var ids = new int[groups.size()][];
        for (var g = 0; g < ids.length; g++) {
            var group = groups.get(g);
            var groupIds = new int[group.size()];
            var i = 0;
            for (var component : group) {
                var type = componentType(component);
                if (changed && type.descriptor().columnCount() == 0) {
                    throw new IllegalArgumentException(component.getName()
                            + " is a tag, which has no value that can change: filter it with added");
                }
                groupIds[i++] = type.id();
            }
            ids[g] = groupIds;
        }
        return ids;
    }

    private void trackAll(int[][] groups) {
        for (var group : groups) {
            for (var id : group) {
                track(id);
            }
        }
    }

    @Override
    public Commands commands() {
        checkNotObserving("World.commands()", "record through the observer's Commands");
        checkState(!ticking, "World.commands() cannot be called during a tick; take Commands as a system parameter");
        var buffer = commands[0];
        if (buffer == null) {
            buffer = new CommandBuffer(
                    this, "World.commands() records only while a cursor opened between ticks is open");
            buffer.recording(openCursors != 0);
            commands[0] = buffer;
        }
        return buffer.commands();
    }

    @Override
    public void trim() {
        checkNotObserving("World.trim()", "trim between ticks, outside observers");
        checkNotFrozen();
        for (var id = 0; id < tables.count(); id++) {
            tables.get(id).trim();
        }
    }

    /// Returns a component's id by binary name.
    ///
    /// @param binaryName the component type's binary name
    /// @return its id, or `-1` if the world has no descriptor for it
    public int componentId(String binaryName) {
        return registry.id(binaryName);
    }

    /// Returns the world's change counter.
    int counter() {
        return support.counter();
    }

    /// Advances the world's change counter.
    ///
    /// @return its new value
    int advance() {
        return support.advanceCounter();
    }

    /// Sets the change counter and the counter of the last clamp, for tests of the clamp and the wrap-around.
    void seedCounter(int counter, int lastClamp) {
        support.seedCounter(counter);
        this.lastClamp = lastClamp;
    }

    /// Hands the world the systems whose last starts the clamp raises; at engine build.
    void systems(GeneratedSystem[] systems) {
        this.systems = systems.clone();
    }

    /// Starts tracking a component's changes, from now on: every table holding it, existing or later, gets its stamp
    /// columns, filled with the current counter. Nothing happens if it is tracked already.
    void track(int componentId) {
        if (tracked[componentId]) {
            return;
        }
        tracked[componentId] = true;
        var counter = counter();
        var observers = this.observers;
        if (observers != null) {
            observers.track(componentId, counter);
        }
        for (var id = 0; id < tables.count(); id++) {
            var table = tables.get(id);
            if (table.contains(componentId)) {
                table.track(componentId, counter);
            }
        }
    }

    /// Tells whether a component's changes are tracked.
    boolean tracked(int componentId) {
        return tracked[componentId];
    }

    // A new table gets the stamp columns of every tracked component it holds.
    private void trackIn(Table table) {
        var counter = counter();
        for (var id = 0; id < tracked.length; id++) {
            if (tracked[id] && table.contains(id)) {
                table.track(id, counter);
            }
        }
    }

    /// Runs the clamp if the counter advanced 2^30 times since the last one: every stamp and latest stamp older than
    /// F = counter - 2^29 becomes F, and every last start of a system or a world query older than F - 1 becomes
    /// F - 1, never-run systems excepted, and likewise every observer's. Called where no system or observer
    /// runs, before the counter advances there: at the start of a tick, once its checks passed, at the start of a
    /// world query's pass and at its build, before `World.commands()` is applied when the last cursor closes, and
    /// at the start of a structural call between ticks once the engine has observers. Allocates nothing.
    void clampIfDue() {
        var counter = counter();
        if (Integer.compareUnsigned(counter - lastClamp, CLAMP_PERIOD) < 0) {
            return;
        }
        var floor = counter - CLAMP_AGE;
        for (var id = 0; id < tables.count(); id++) {
            tables.get(id).clampStamps(floor);
        }
        for (var system : systems) {
            system.clampStart(floor - 1);
        }
        var observers = this.observers;
        if (observers != null) {
            observers.clampStarts(floor - 1);
        }
        for (var i = 0; i < changeQueries.size(); i++) {
            changeQueries.get(i).clampStart(floor - 1);
        }
        lastClamp = counter;
    }

    /// Stamps an add applied to a row: a fresh add (the entity did not have the component) stamps `added`, and
    /// `changed` for a data component; an overwrite stamps `changed` only, and nothing for a tag. Both raise the
    /// latest stamp. Nothing happens if the table does not track the component.
    void stampAdd(Table table, int row, int componentId, boolean fresh) {
        var added = table.addedStamps(componentId);
        if (added == null) {
            return;
        }
        var changed = table.changedStamps(componentId);
        if (changed == null && !fresh) {
            return;
        }
        var stamp = counter();
        if (fresh) {
            added[row] = stamp;
        }
        if (changed != null) {
            changed[row] = stamp;
        }
        table.raiseLatestStamp(componentId, stamp);
    }

    /// Hands the world its engine's observers; at engine build, after which changes fire their events.
    void observers(Observers observers) {
        this.observers = observers;
        listen(observers);
    }

    /// Returns the engine's observers, or `null` before engine build or if it has none.
    @Nullable
    Observers observers() {
        return observers;
    }

    /// Records the addition of a component to an entity that did not hold it, if its additions are observed.
    void added(int componentId, long entity) {
        var observers = this.observers;
        if (observers != null && observers.addObserved(componentId)) {
            observers.added(componentId, entity);
        }
    }

    /// Counts an observer starting to run: structural changes are refused until it returns.
    void enterObserver() {
        observerDepth++;
    }

    /// Counts an observer returning.
    void exitObserver() {
        observerDepth--;
    }

    /// Resets the observer count, when a flush or a call fails.
    void resetObservers() {
        observerDepth = 0;
    }

    /// Tells whether an observer is running.
    boolean observing() {
        return observerDepth != 0;
    }

    /// Sets the observer count; for the test of the tick checks' order, whose observer-before-cursor case the API
    /// cannot reach.
    void observerDepth(int depth) {
        observerDepth = depth;
    }

    /// Starts a structural call between ticks, a round of its own: the clamp check, and the events a failed call
    /// left, which are dropped.
    void startCall() {
        var observers = this.observers;
        if (observers != null) {
            clampIfDue();
            if (observers.pending()) {
                observers.fail();
            }
        }
    }

    /// Ends a structural call between ticks: its round's observers run, then the passes of their buffers. If one
    /// throws, the pending events and the observers' buffers are discarded and the throwable propagates; what was
    /// applied stays applied.
    void endCall() {
        var observers = this.observers;
        if (observers == null || !observers.pending()) {
            return;
        }
        var completed = false;
        try {
            observers.round();
            observers.passes();
            completed = true;
        } finally {
            if (completed) {
                observers.reset();
            } else {
                observers.fail();
            }
        }
    }

    /// Returns the number of components, the length of component masks.
    ///
    /// @return the number of components
    public int componentCount() {
        return registry.size();
    }

    /// Registers a table listener, a system matcher or a query, and tells it about every existing table.
    void listen(TableListener listener) {
        tables.listen(listener);
    }

    /// Returns the depth of each query's cursor pool.
    int cursorPoolDepth() {
        return cursorPoolDepth;
    }

    /// Resolves an aspect given by binary names, for a system or a `Query` parameter.
    ///
    /// @throws IllegalStateException naming the member and the component if a component has no descriptor
    /// @throws IllegalArgumentException if a query's aspect has no requirement, or if the aspect can never match
    AspectMasks masks(String member, List<String> all, List<String> none, List<String> any, boolean query) {
        return AspectMasks.of(
                ids(member, all), ids(member, none), ids(member, any), this::componentName, registry.size(), query);
    }

    /// Counts a cursor opened between ticks: the first one freezes the structure and opens `World.commands()`.
    void cursorOpened() {
        var buffer = commands[0];
        if (openCursors++ == 0 && buffer != null) {
            buffer.recording(true);
        }
    }

    /// Counts a cursor returned between ticks: the last one closes `World.commands()` and applies it. If applying
    /// throws, the buffer is discarded, as a failed tick discards its buffers, and the throwable propagates.
    void cursorReturned() {
        var buffer = commands[0];
        if (--openCursors != 0 || buffer == null) {
            return;
        }
        buffer.recording(false);
        var applied = false;
        try {
            clampIfDue();
            flusher.flush(commands, 0, 1);
            applied = true;
        } finally {
            if (!applied) {
                buffer.discard();
            }
        }
    }

    /// Returns the number of cursors opened between ticks and not returned yet.
    int openCursors() {
        return openCursors;
    }

    /// Tells whether structural changes are refused: during a tick, or while a cursor is open.
    boolean frozen() {
        return ticking || openCursors != 0;
    }

    Tables tables() {
        return tables;
    }

    Table tableOf(long entity) {
        return tables.get(records.table(EntityRecords.index(entity)));
    }

    int rowOf(long entity) {
        return records.row(EntityRecords.index(entity));
    }

    EntityRecords records() {
        return records;
    }

    BufferIds bufferIds() {
        return bufferIds;
    }

    Flusher flusher() {
        return flusher;
    }

    StoreSupportImpl support() {
        return support;
    }

    ComponentDescriptor[] descriptors() {
        return registry.descriptors();
    }

    String componentName(int componentId) {
        return registry.type(componentId).descriptor().type().getName();
    }

    Object defaults(int componentId) {
        return registry.type(componentId).defaultInstance();
    }

    boolean ticking() {
        return ticking;
    }

    void ticking(boolean ticking) {
        this.ticking = ticking;
    }

    /// Returns where a live entity's row is: its table id in the high 32 bits, the row in the low ones.
    long locate(long entity) {
        checkAlive(entity);
        var index = EntityRecords.index(entity);
        return (long) records.table(index) << Integer.SIZE | records.row(index);
    }

    /// Tells whether a real handle is alive.
    boolean isAliveEntity(long entity) {
        return records.isAlive(entity);
    }

    /// Tells whether an entity is alive and has a component.
    boolean hasComponent(long entity, int componentId) {
        checkNotProvisional(entity);
        return records.isAlive(entity)
                && tables.get(records.table(EntityRecords.index(entity))).contains(componentId);
    }

    /// Creates an entity in the empty table.
    long createEntity() {
        return createEntity(tables.root());
    }

    /// Creates an entity in a table; the cells of its row are left for the caller to fill.
    long createEntity(Table table) {
        var entity = records.allocate();
        records.place(EntityRecords.index(entity), table.id(), table.append(entity));
        var observers = this.observers;
        if (observers != null) {
            observers.created(entity);
        }
        return entity;
    }

    /// Moves a live entity's row from its table to another; the cells of components the source lacks are left for
    /// the caller to fill.
    void moveEntity(long entity, Table source, Table target) {
        move(EntityRecords.index(entity), source, target);
    }

    /// Destroys a live entity.
    void destroyEntity(long entity) {
        var index = EntityRecords.index(entity);
        var table = tables.get(records.table(index));
        var row = records.row(index);
        var observers = this.observers;
        if (observers != null) {
            observers.destroying(entity, table, row);
        }
        var moved = table.swapRemove(row);
        if (moved != 0L) {
            records.moveTo(EntityRecords.index(moved), row);
        }
        records.free(index);
    }

    /// Adds a component with a value to a live entity, or overwrites it in place if present.
    void addValue(long entity, int componentId, Object value) {
        var descriptor = registry.type(componentId).descriptor();
        var index = EntityRecords.index(entity);
        var source = tables.get(records.table(index));
        if (source.contains(componentId)) {
            overwrite(source, records.row(index), componentId, descriptor, value);
            stampAdd(source, records.row(index), componentId, false);
            return;
        }
        var target = tables.withComponent(source, componentId);
        var targetRow = target.append(entity);
        // The value is copied before the row moves, and its row dropped if the copy throws (the user's own getter),
        // so a failed add leaves the entity exactly as it was.
        var copied = false;
        try {
            descriptor.copyIn(value, target, target.column(componentId), targetRow);
            copied = true;
        } finally {
            if (!copied) {
                target.swapRemove(targetRow);
            }
        }
        finishMove(index, source, target, targetRow);
        stampAdd(target, targetRow, componentId, true);
        added(componentId, entity);
    }

    /// Adds a component to a live entity from a row of a buffer's table, or overwrites it in place if present.
    void addFrom(long entity, int componentId, Table buffer, int slot) {
        var index = EntityRecords.index(entity);
        var source = tables.get(records.table(index));
        if (source.contains(componentId)) {
            source.copyComponent(componentId, records.row(index), buffer, slot);
            stampAdd(source, records.row(index), componentId, false);
            return;
        }
        var target = tables.withComponent(source, componentId);
        var targetRow = target.append(entity);
        target.copyComponent(componentId, targetRow, buffer, slot);
        finishMove(index, source, target, targetRow);
        stampAdd(target, targetRow, componentId, true);
        added(componentId, entity);
    }

    /// Removes a component from a live entity; nothing happens if it does not have it.
    void removeComponent(long entity, int componentId) {
        var index = EntityRecords.index(entity);
        var source = tables.get(records.table(index));
        if (source.contains(componentId)) {
            var observers = this.observers;
            if (observers != null && observers.removeObserved(componentId)) {
                observers.removing(componentId, entity, source, records.row(index));
            }
            move(index, source, tables.withoutComponent(source, componentId));
        }
    }

    /// Checks that a handle is real and alive.
    void checkAlive(long entity) {
        checkNotProvisional(entity);
        if (!records.isAlive(entity)) {
            throw new IllegalArgumentException("Entity " + entity + " is not alive");
        }
    }

    // The value goes through a one-row scratch table first, so a copy that throws (the user's own getter) leaves
    // the entity's row as it was.
    private void overwrite(Table table, int row, int componentId, ComponentDescriptor descriptor, Object value) {
        if (descriptor.columnCount() == 0) {
            return;
        }
        var scratchTable = scratch[componentId];
        if (scratchTable == null) {
            scratchTable = new Table(0, registry.descriptors(), new int[] {componentId}, SCRATCH_CAPACITY);
            scratch[componentId] = scratchTable;
        }
        var scratchRow = scratchTable.append(0L);
        try {
            descriptor.copyIn(value, scratchTable, scratchTable.column(componentId), scratchRow);
            table.copyComponent(componentId, row, scratchTable, scratchRow);
        } finally {
            scratchTable.clear();
        }
    }

    // Moves a live entity's row to another table; the cells of components the target lacks are dropped, and those
    // of components the source lacks are left for the caller.
    private void move(int index, Table source, Table target) {
        var targetRow = target.append(source.entities()[records.row(index)]);
        finishMove(index, source, target, targetRow);
    }

    // Moves a live entity's row into a row already appended to the target table for it.
    private void finishMove(int index, Table source, Table target, int targetRow) {
        var row = records.row(index);
        source.moveRow(row, target, targetRow);
        var moved = source.swapRemove(row);
        if (moved != 0L) {
            records.moveTo(EntityRecords.index(moved), row);
        }
        records.place(index, target.id(), targetRow);
    }

    private ComponentType componentType(Class<?> component) {
        if (!(registry.resolve(component) instanceof ComponentType type)) {
            throw notAComponent(component);
        }
        if (type.descriptor().type() != component) {
            throw new IllegalArgumentException(
                    component.getName() + " is not a component type itself; its component is "
                            + type.descriptor().type().getName());
        }
        return type;
    }

    private void checkNotObserving(String call, String instead) {
        if (observerDepth != 0) {
            throw new IllegalStateException(call + " cannot be called from an observer; " + instead);
        }
    }

    private void checkNotFrozen() {
        checkNotObserving("Structural World calls", "record them through the observer's Commands");
        checkState(!ticking, "Structural changes are frozen during a tick; record them through Commands");
        checkState(
                openCursors == 0,
                "Structural changes are frozen while a cursor is open; record them through World.commands()");
    }

    private BitSet ids(Set<Class<?>> components) {
        var ids = new BitSet(registry.size());
        for (var component : components) {
            ids.set(componentType(component).id());
        }
        return ids;
    }

    private BitSet ids(String member, List<String> components) {
        var ids = new BitSet(registry.size());
        for (var component : components) {
            var id = registry.id(component);
            if (id < 0) {
                throw new IllegalStateException("System " + member + " uses component " + component
                        + ", which has no descriptor: compile it with ecs-processor");
            }
            ids.set(id);
        }
        return ids;
    }

    private static void checkNotProvisional(long entity) {
        if (entity < 0) {
            throw new IllegalArgumentException("Entity " + entity
                    + " is a provisional handle from Commands.create; it is real only once its buffer is applied");
        }
    }

    // The one unchecked conversion of the runtime. Invariant: the descriptor of a component C creates its generated
    // $C$$Store, which extends Store<C>, and stores[id] holds only what the descriptor of component id created.
    @SuppressWarnings("unchecked")
    private <C> Store<C> worldStore(Class<C> component) {
        var type = componentType(component);
        var store = stores[type.id()];
        if (store == null) {
            store = type.descriptor().newStore(support, type.id());
            stores[type.id()] = store;
        }
        return (Store<C>) store;
    }

    private static IllegalArgumentException notAComponent(Class<?> type) {
        return new IllegalArgumentException("Not a component type: " + type.getName());
    }
}
