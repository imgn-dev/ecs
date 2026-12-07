package be.imgn.ecs.internal;

import static be.imgn.gaia.core.base.Preconditions.checkState;
import static java.util.Objects.requireNonNull;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Commands;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.OnTargetDestroyed;
import be.imgn.ecs.Query;
import be.imgn.ecs.RelationStore;
import be.imgn.ecs.Store;
import be.imgn.ecs.Template;
import be.imgn.ecs.World;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.Table;
import be.imgn.inject.ExposeAs;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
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
    // Set by Engine.close(): ticks and activation throw from then on, the world stays usable.
    private boolean closed;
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
    // Indexed by component id: the relative columns of its @EntityRef members, null when it has none.
    private final int[] @Nullable [] referenceColumns;
    // Indexed by component id: the relative column of its target, -1 when it is not a relationship.
    private final int[] relationTargets;
    // Indexed by component id: a relationship's policy, null for other components.
    private final @Nullable OnTargetDestroyed[] policies;
    // The relationship components' ids, ascending.
    private final int[] relationIds;
    // The reverse index, created on the first link of any relationship.
    private @Nullable Relations relations;
    // The snapshot writer and reader, over the catalogue of the serialized components.
    private final SnapshotWriter writer;
    private final SnapshotReader reader;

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
        var descriptors = registry.descriptors();
        referenceColumns = new int[descriptors.length][];
        relationTargets = new int[descriptors.length];
        policies = new OnTargetDestroyed[descriptors.length];
        var relationships = new ArrayList<Integer>();
        for (var id = 0; id < descriptors.length; id++) {
            var descriptor = descriptors[id];
            var references = new ArrayList<Integer>();
            for (var column = 0; column < descriptor.columnCount(); column++) {
                if (descriptor.entityRef(column)) {
                    references.add(column);
                }
            }
            if (!references.isEmpty()) {
                referenceColumns[id] =
                        references.stream().mapToInt(Integer::intValue).toArray();
            }
            relationTargets[id] = descriptor.relationTarget();
            policies[id] = descriptor.onTargetDestroyed();
            if (descriptor.relationTarget() >= 0) {
                relationships.add(id);
            }
        }
        relationIds = relationships.stream().mapToInt(Integer::intValue).toArray();
        var catalogue = Catalogue.of(descriptors);
        writer = new SnapshotWriter(this, catalogue);
        reader = new SnapshotReader(this, catalogue);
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
        var type = valueType(component);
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
        checkNotRelationship(type.id());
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
    public <C> RelationStore<C> relationStore(Class<C> relationship) {
        checkNotObserving("World.relationStore", "take the store as a RelationStore parameter");
        checkState(
                !ticking, "World.relationStore cannot be called during a tick; take the store as a system parameter");
        requireNonNull(relationship, "relationship");
        if (relationTargets[componentType(relationship).id()] < 0) {
            throw new IllegalArgumentException(relationship.getName() + " is not a @Relation component");
        }
        if (!(worldStore(relationship) instanceof RelationStore<C> store)) {
            throw new IllegalStateException("The store of " + relationship.getName()
                    + " is not a RelationStore: recompile it with ecs-processor");
        }
        return store;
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
        var state = QueryState.create(this, masks, false, cursorPoolDepth, changed, added);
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
            buffer = CommandBuffer.newBuffer(
                    this, "World.commands() records only while a cursor opened between ticks is open");
            buffer.recording(openCursors != 0);
            commands[0] = buffer;
        }
        return buffer.commands();
    }

    @Override
    public Template.Builder template() {
        checkTemplateCall("World.template()");
        return new TemplateBuilder(this);
    }

    @Override
    public long spawn(Template template) {
        checkNotFrozen();
        requireNonNull(template, "template");
        var state = templateState(template);
        var relations = state.relations();
        for (var k = 0; k < relations.length; k++) {
            if (!records.isAlive(state.relationTarget(k))) {
                throw new IllegalArgumentException("The target " + state.relationTarget(k) + " of the template's "
                        + componentName(relations[k]) + " is not alive");
            }
        }
        startCall();
        var entity = spawnEntity(state);
        endCall();
        return entity;
    }

    /// Returns the state of a template of this world.
    ///
    /// @throws IllegalArgumentException if another world built it
    TemplateState templateState(Template template) {
        var state = ApiAccess.templates().state(template);
        if (state.world() != this) {
            throw new IllegalArgumentException("The template was built by another world");
        }
        return state;
    }

    /// Checks that a template can be built or derived now: not from an observer, not during a tick.
    void checkTemplateCall(String call) {
        checkNotObserving(call, "build templates between ticks");
        checkState(!ticking, call + " cannot be called during a tick; build templates between ticks");
    }

    /// Checks that a template can be built now, which may create and match a table: not from an observer, not
    /// during a tick, not while a cursor is open.
    void checkTemplateBuild() {
        checkTemplateCall("Template.Builder.build()");
        checkState(
                openCursors == 0,
                "Template.Builder.build() cannot be called while a cursor is open: it may create a table");
    }

    /// Spawns an entity of a template whose relationship targets are alive: one row inserted into the template's
    /// table, a copy of its row, then the stamps, links and events of a creation followed by one add per component.
    long spawnEntity(TemplateState state) {
        var table = state.target();
        var entity = createEntity(table);
        var row = rowOf(entity);
        table.copyRow(row, state.row(), 0);
        spawned(entity, table, row, state);
        return entity;
    }

    /// Spawns an entity of a template at a flush, applying the policy of each relationship whose target is dead: a
    /// `REMOVE` relationship is left out, the row inserted straight into the table without it; a `NONE` one is
    /// stored unlinked; a `DESTROY_SOURCE` one destroys the spawned entity once its events are recorded, through
    /// the hooked destroy path. Returns the entity's handle, dead in that last case.
    long spawnAt(TemplateState state) {
        if (state.targetsAlive()) {
            return spawnEntity(state);
        }
        var relations = state.relations();
        var table = state.target();
        var destroy = false;
        for (var k = 0; k < relations.length; k++) {
            if (!records.isAlive(state.relationTarget(k))) {
                var policy = policy(relations[k]);
                if (policy == OnTargetDestroyed.REMOVE) {
                    table = tables.withoutComponent(table, relations[k]);
                } else if (policy == OnTargetDestroyed.DESTROY_SOURCE) {
                    destroy = true;
                }
            }
        }
        var entity = createEntity(table);
        var row = rowOf(entity);
        if (table == state.target()) {
            table.copyRow(row, state.row(), 0);
        } else {
            state.row().moveRow(0, table, row);
        }
        spawned(entity, table, row, state);
        if (destroy) {
            destroyEntity(entity);
        }
        return entity;
    }

    /// Stamps, links and records the add events of a spawned row, for each template component its table holds: a
    /// fresh add each, stamped with the current counter. A dead target is never linked.
    void spawned(long entity, Table table, int row, TemplateState state) {
        var tracks = table.tracksAny();
        var observers = this.observers;
        for (var component : state.components()) {
            if (!table.contains(component)) {
                continue;
            }
            if (tracks) {
                stampAdd(table, row, component, true);
            }
            if (relationTargets[component] >= 0) {
                link(component, entity, target(table, row, component));
            }
            if (observers != null && observers.addObserved(component)) {
                observers.added(component, entity);
            }
        }
    }

    @Override
    public void trim() {
        checkNotObserving("World.trim()", "trim between ticks, outside observers");
        checkNotFrozen();
        for (var id = 0; id < tables.count(); id++) {
            tables.get(id).trim();
        }
        records.trimSpare();
        reader.trim();
    }

    @Override
    public void writeSnapshot(DataOutput out) throws IOException {
        checkSnapshotCall("World.writeSnapshot");
        requireNonNull(out, "out");
        writer.writeSnapshot(out);
    }

    @Override
    public void readSnapshot(DataInput in) throws IOException {
        checkSnapshotCall("World.readSnapshot");
        requireNonNull(in, "in");
        startCall();
        reader.readSnapshot(in);
        endCall();
    }

    @Override
    public void writeTemplate(Template template, DataOutput out) throws IOException {
        requireNonNull(template, "template");
        requireNonNull(out, "out");
        writer.writeTemplate(templateState(template), out);
    }

    @Override
    public Template readTemplate(DataInput in) throws IOException {
        checkSnapshotCall("World.readTemplate");
        requireNonNull(in, "in");
        return reader.readTemplate(in);
    }

    // The order of create(): an observer running, a tick running, a cursor open. The messages are built only when
    // thrown, so a snapshot written between ticks allocates nothing.
    private void checkSnapshotCall(String call) {
        checkNotObserving(call, "load and save between ticks, outside observers");
        if (ticking) {
            throw new IllegalStateException(call + " cannot be called during a tick; load and save between ticks");
        }
        if (openCursors != 0) {
            throw new IllegalStateException(call
                    + " cannot be called while a cursor is open: a pending World.commands() would change the world");
        }
    }

    /// Returns the snapshot reader; for tests.
    SnapshotReader reader() {
        return reader;
    }

    /// Removes a relationship whose target is dead from an entity a load or a spawn just created: the row moves
    /// to the table without it, with no event, as if the entity never had it.
    void dropComponent(long entity, int componentId) {
        var index = EntityRecords.index(entity);
        var source = tables.get(records.table(index));
        if (source.contains(componentId)) {
            move(index, source, tables.withoutComponent(source, componentId));
        }
    }

    /// Returns a component's id by binary name.
    ///
    /// @param binaryName the component type's binary name
    /// @return its id, or `-1` if the world has no descriptor for it
    public int componentId(String binaryName) {
        return registry.id(binaryName);
    }

    /// Returns a component's descriptor by binary name.
    ///
    /// @param binaryName the component type's binary name
    /// @return its descriptor, or `null` if the world has none for it
    @Nullable
    ComponentDescriptor descriptor(String binaryName) {
        var id = registry.id(binaryName);
        return id < 0 ? null : registry.type(id).descriptor();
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

    /// Tells whether the engine was closed.
    boolean closed() {
        return closed;
    }

    /// Marks the engine closed.
    void markClosed() {
        closed = true;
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

    /// Destroys a live entity. If it is the target of relationships, their policies apply to its sources first,
    /// and the sources a cascade destroys follow, breadth first, each destroyed once.
    void destroyEntity(long entity) {
        var relations = this.relations;
        if (relations == null) {
            destroyRow(entity, null);
            return;
        }
        relations.push(entity);
        try {
            for (var next = relations.pop(); next != 0L; next = relations.pop()) {
                if (records.isAlive(next)) {
                    releaseSources(relations, next);
                    destroyRow(next, relations);
                }
            }
        } finally {
            relations.endDrain();
        }
    }

    // Applies the policies to the sources of a target about to be destroyed: relationship components in id order,
    // each list in list order, every list unlinked.
    private void releaseSources(Relations relations, long target) {
        for (var relation : relationIds) {
            var policy = requireNonNull(policies[relation]);
            var source = relations.takeList(relation, target);
            while (source != 0) {
                var index = source - 1;
                source = relations.detach(relation, index);
                if (policy == OnTargetDestroyed.REMOVE) {
                    removeComponent(records.handle(index), relation);
                } else if (policy == OnTargetDestroyed.DESTROY_SOURCE) {
                    relations.push(records.handle(index));
                }
            }
        }
    }

    // Destroys a live entity's row, unlinking it as a source of its relationships; `relations` is the index the
    // caller read, null while no relationship was ever linked.
    private void destroyRow(long entity, @Nullable Relations relations) {
        var index = EntityRecords.index(entity);
        var table = tables.get(records.table(index));
        var row = records.row(index);
        if (relations != null) {
            for (var relation : relationIds) {
                if (table.contains(relation)) {
                    relations.unlink(relation, index, target(table, row, relation));
                }
            }
        }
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

    /// Adds a component with a value to a live entity, or overwrites it in place if present. The value's entity
    /// references are checked once copied, before the entity changes: a provisional one, or a relationship's target
    /// that is `0L` or dead, throws and leaves the entity as it was.
    void addValue(long entity, int componentId, Object value) {
        var descriptor = registry.type(componentId).descriptor();
        var index = EntityRecords.index(entity);
        var source = tables.get(records.table(index));
        var relation = relationTargets[componentId] >= 0;
        if (source.contains(componentId)) {
            var row = records.row(index);
            var before = relation ? target(source, row, componentId) : 0L;
            overwrite(source, row, componentId, descriptor, value);
            stampAdd(source, row, componentId, false);
            if (relation) {
                relink(componentId, entity, true, before, target(source, row, componentId));
            }
            return;
        }
        var target = tables.withComponent(source, componentId);
        var targetRow = target.append(entity);
        // The value is copied and checked before the row moves, and its row dropped if either throws (the user's own
        // getter, a provisional or dead reference), so a failed add leaves the entity exactly as it was.
        var copied = false;
        try {
            descriptor.copyIn(value, target, target.column(componentId), targetRow);
            checkReferences(target, targetRow, componentId);
            copied = true;
        } finally {
            if (!copied) {
                target.swapRemove(targetRow);
            }
        }
        finishMove(index, source, target, targetRow);
        if (relation) {
            link(componentId, entity, target(target, targetRow, componentId));
        }
        stampAdd(target, targetRow, componentId, true);
        added(componentId, entity);
    }

    /// Adds a component to a live entity from a row of a buffer's table, or overwrites it in place if present; a
    /// relationship is relinked from its new target, and stays unlinked if that target is dead.
    void addFrom(long entity, int componentId, Table buffer, int slot) {
        var index = EntityRecords.index(entity);
        var source = tables.get(records.table(index));
        var relation = relationTargets[componentId] >= 0;
        if (source.contains(componentId)) {
            var row = records.row(index);
            var before = relation ? target(source, row, componentId) : 0L;
            source.copyComponent(componentId, row, buffer, slot);
            stampAdd(source, row, componentId, false);
            if (relation) {
                relink(componentId, entity, true, before, target(source, row, componentId));
            }
            return;
        }
        var target = tables.withComponent(source, componentId);
        var targetRow = target.append(entity);
        target.copyComponent(componentId, targetRow, buffer, slot);
        finishMove(index, source, target, targetRow);
        if (relation) {
            relink(componentId, entity, false, 0L, target(target, targetRow, componentId));
        }
        stampAdd(target, targetRow, componentId, true);
        added(componentId, entity);
    }

    /// Removes a component from a live entity; nothing happens if it does not have it. A relationship is unlinked.
    void removeComponent(long entity, int componentId) {
        var index = EntityRecords.index(entity);
        var source = tables.get(records.table(index));
        if (source.contains(componentId)) {
            var row = records.row(index);
            var relations = this.relations;
            if (relations != null && relationTargets[componentId] >= 0) {
                relations.unlink(componentId, index, target(source, row, componentId));
            }
            var observers = this.observers;
            if (observers != null && observers.removeObserved(componentId)) {
                observers.removing(componentId, entity, source, row);
            }
            move(index, source, tables.withoutComponent(source, componentId));
        }
    }

    /// Returns the relative columns of a component's entity references, or `null` if it has none.
    int @Nullable [] referenceColumns(int componentId) {
        return referenceColumns[componentId];
    }

    /// Returns the relative column of a relationship's target, or `-1` if the component is not a relationship.
    int relationTarget(int componentId) {
        return relationTargets[componentId];
    }

    /// Returns a relationship's policy.
    OnTargetDestroyed policy(int componentId) {
        return requireNonNull(policies[componentId]);
    }

    /// Returns the target of a relationship in a row of a table holding it.
    long target(Table table, int row, int relation) {
        return table.longs(table.column(relation) + relationTargets[relation])[row];
    }

    /// Moves an entity's link of a relationship from its state before a change to its state after it: `had` and
    /// `before` before, the relationship held with `after` after. A target kept is kept in place; a dead target is
    /// never linked.
    void relink(int relation, long entity, boolean had, long before, long after) {
        if (had && before == after) {
            return;
        }
        var relations = this.relations;
        if (had && relations != null) {
            relations.unlink(relation, EntityRecords.index(entity), before);
        }
        link(relation, entity, after);
    }

    /// Tells whether an entity is linked as a source of a relationship.
    boolean linked(int relation, long entity) {
        var relations = this.relations;
        return relations != null && relations.next(relation, EntityRecords.index(entity)) != 0;
    }

    /// Unlinks an entity that held a relationship and no longer does.
    void unlink(int relation, long entity, long before) {
        var relations = this.relations;
        if (relations != null) {
            relations.unlink(relation, EntityRecords.index(entity), before);
        }
    }

    // Links a source under its target, unless the target is dead; creates the index on the first link.
    private void link(int relation, long entity, long target) {
        if (!records.isAlive(target)) {
            return;
        }
        var relations = this.relations;
        if (relations == null) {
            relations = new Relations(records, registry.size());
            this.relations = relations;
        }
        relations.link(relation, EntityRecords.index(entity), target);
    }

    /// Returns the most recently linked source of a target, or `0L` if it has none.
    long firstSource(int relation, long target) {
        checkNotProvisional(target);
        var relations = this.relations;
        if (relations == null || !records.isAlive(target)) {
            return 0L;
        }
        var first = relations.first(relation, target);
        return first == 0 ? 0L : records.handle(first - 1);
    }

    /// Returns the source after a linked source, or `0L` at the end of its list.
    long nextSource(int relation, long source) {
        checkAlive(source);
        var relations = this.relations;
        var next = relations == null ? 0 : relations.next(relation, EntityRecords.index(source));
        if (next == 0) {
            throw new IllegalArgumentException(
                    "Entity " + source + " is not linked as a source of " + componentName(relation));
        }
        return next == Relations.END ? 0L : records.handle(next - 1);
    }

    /// Returns the reverse index, or `null` before the first link.
    @Nullable
    Relations relations() {
        return relations;
    }

    /// The checks of an immediate add or of a template value, on the row the value was copied into: no provisional
    /// reference, and a relationship's target alive.
    void checkReferences(Table table, int row, int componentId) {
        var columns = referenceColumns[componentId];
        if (columns == null) {
            return;
        }
        var first = table.column(componentId);
        for (var column : columns) {
            var reference = table.longs(first + column)[row];
            if (reference < 0L) {
                throw new IllegalArgumentException("Entity reference " + reference + " of a "
                        + componentName(componentId) + " value is a provisional handle from Commands.create;"
                        + " it is real only once its buffer is applied");
            }
        }
        if (relationTargets[componentId] >= 0) {
            var target = table.longs(first + relationTargets[componentId])[row];
            if (!records.isAlive(target)) {
                throw new IllegalArgumentException(
                        "The target " + target + " of a " + componentName(componentId) + " value is not alive");
            }
        }
    }

    /// Resolves the component of a value from its class.
    ///
    /// @throws IllegalArgumentException if the class is not a component, or is several components at once
    ComponentType valueType(Object value) {
        return switch (registry.resolve(value.getClass())) {
            case ComponentType resolved -> resolved;
            case NotAComponent _ -> throw notAComponent(value.getClass());
            case AmbiguousComponent ambiguous ->
                throw new IllegalArgumentException(value.getClass().getName() + " is several components at once: "
                        + String.join(", ", ambiguous.components()));
        };
    }

    /// Throws if a component is a relationship, which is added with a value only.
    void checkNotRelationship(int componentId) {
        if (relationTargets[componentId] >= 0) {
            throw new IllegalArgumentException("A relationship is added with a value: " + componentName(componentId));
        }
    }

    /// Checks that a handle is real and alive.
    void checkAlive(long entity) {
        checkNotProvisional(entity);
        if (!records.isAlive(entity)) {
            throw new IllegalArgumentException("Entity " + entity + " is not alive");
        }
    }

    // The value goes through a one-row scratch table first, so a copy that throws (the user's own getter) or a
    // reference that fails its check leaves the entity's row as it was.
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
            checkReferences(scratchTable, scratchRow, componentId);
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

    /// Resolves a component type given as its own class.
    ///
    /// @throws IllegalArgumentException if the class is not a component type itself
    ComponentType exactType(Class<?> component) {
        return componentType(component);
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
