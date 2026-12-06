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
import be.imgn.ecs.spi.Table;
import be.imgn.inject.ExposeAs;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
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

    private final ComponentRegistry registry;
    private final Tables tables;
    private final EntityRecords records = new EntityRecords();
    private final BufferIds bufferIds = new BufferIds();
    private final Flusher flusher = new Flusher();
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
    }

    @Override
    public long create() {
        checkNotFrozen();
        return createEntity();
    }

    @Override
    public void destroy(long entity) {
        checkNotFrozen();
        checkAlive(entity);
        destroyEntity(entity);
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
        addValue(entity, type.id(), component);
    }

    @Override
    public void add(long entity, Class<?> component) {
        checkNotFrozen();
        requireNonNull(component, "component");
        var type = componentType(component);
        checkAlive(entity);
        addValue(entity, type.id(), type.defaultInstance());
    }

    @Override
    public void remove(long entity, Class<?> component) {
        checkNotFrozen();
        requireNonNull(component, "component");
        var type = componentType(component);
        checkAlive(entity);
        removeComponent(entity, type.id());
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
        checkState(!ticking, "World.store cannot be called during a tick; take the store as a system parameter");
        requireNonNull(component, "component");
        return worldStore(component);
    }

    @Override
    public Query query(Aspect aspect) {
        checkState(!ticking, "World.query cannot be called during a tick; take the query as a system parameter");
        requireNonNull(aspect, "aspect");
        var masks = AspectMasks.of(
                ids(aspect.required()),
                ids(aspect.excluded()),
                ids(aspect.alternatives()),
                this::componentName,
                registry.size(),
                true);
        var state = new QueryState(this, masks, false, cursorPoolDepth);
        tables.listen(state);
        return state.query();
    }

    @Override
    public Commands commands() {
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
    }

    /// Adds a component to a live entity from a row of a buffer's table, or overwrites it in place if present.
    void addFrom(long entity, int componentId, Table buffer, int slot) {
        var index = EntityRecords.index(entity);
        var source = tables.get(records.table(index));
        if (source.contains(componentId)) {
            source.copyComponent(componentId, records.row(index), buffer, slot);
            return;
        }
        var target = tables.withComponent(source, componentId);
        var targetRow = target.append(entity);
        target.copyComponent(componentId, targetRow, buffer, slot);
        finishMove(index, source, target, targetRow);
    }

    /// Removes a component from a live entity; nothing happens if it does not have it.
    void removeComponent(long entity, int componentId) {
        var index = EntityRecords.index(entity);
        var source = tables.get(records.table(index));
        if (source.contains(componentId)) {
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

    private void checkNotFrozen() {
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
