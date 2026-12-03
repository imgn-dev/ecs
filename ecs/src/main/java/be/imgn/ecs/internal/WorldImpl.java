package be.imgn.ecs.internal;

import static java.util.Objects.requireNonNull;

import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.World;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.Table;
import be.imgn.inject.ExposeAs;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.Set;

/// The world: entity records, the tables and the component registry.
///
/// Building it registers every component and creates each one's default instance, so a component constructor that
/// throws fails the world, hence engine build, whether or not a system uses that component.
@Singleton
@ExposeAs({World.class, WorldImpl.class})
public final class WorldImpl implements World {

    private final ComponentRegistry registry;
    private final Tables tables;
    private final EntityRecords records = new EntityRecords();

    /// Creates a world over a set of components.
    ///
    /// @param components the components' descriptors
    /// @param config the engine configuration
    /// @throws IllegalArgumentException if two descriptors describe the same component
    @Inject
    public WorldImpl(Set<ComponentDescriptor> components, EngineConfig config) {
        requireNonNull(config, "config");
        registry = new ComponentRegistry(components);
        tables = new Tables(registry.descriptors());
    }

    @Override
    public long create() {
        var entity = records.allocate();
        var root = tables.root();
        records.place(EntityRecords.index(entity), root.id(), root.append(entity));
        return entity;
    }

    @Override
    public void destroy(long entity) {
        checkAlive(entity);
        var index = EntityRecords.index(entity);
        var table = tables.get(records.table(index));
        var row = records.row(index);
        var moved = table.swapRemove(row);
        if (moved != 0L) {
            records.moveTo(EntityRecords.index(moved), row);
        }
        records.free(index);
    }

    @Override
    public void add(long entity, Object component) {
        requireNonNull(component, "component");
        var type = switch (registry.resolve(component.getClass())) {
            case ComponentType resolved -> resolved;
            case NotAComponent _ -> throw notAComponent(component.getClass());
            case AmbiguousComponent ambiguous ->
                throw new IllegalArgumentException(component.getClass().getName() + " is several components at once: "
                        + String.join(", ", ambiguous.components()));
        };
        checkAlive(entity);
        var index = EntityRecords.index(entity);
        var source = tables.get(records.table(index));
        if (source.contains(type.id())) {
            throw new IllegalArgumentException("Entity " + entity + " already has component "
                    + type.descriptor().type().getName());
        }
        var target = tables.withComponent(source, type.id());
        var targetRow = target.append(entity);
        // The value is copied before the row moves, and its row dropped if the copy throws (the user's own getter),
        // so a failed add leaves the entity exactly as it was.
        var copied = false;
        try {
            type.descriptor().copyIn(component, target, target.column(type.id()), targetRow);
            copied = true;
        } finally {
            if (!copied) {
                target.swapRemove(targetRow);
            }
        }
        finishMove(index, source, target, targetRow);
    }

    @Override
    public void remove(long entity, Class<?> component) {
        requireNonNull(component, "component");
        var type = componentType(component);
        checkAlive(entity);
        var index = EntityRecords.index(entity);
        var source = tables.get(records.table(index));
        if (source.contains(type.id())) {
            move(index, source, tables.withoutComponent(source, type.id()));
        }
    }

    @Override
    public boolean has(long entity, Class<?> component) {
        requireNonNull(component, "component");
        var type = componentType(component);
        return records.isAlive(entity)
                && tables.get(records.table(EntityRecords.index(entity))).contains(type.id());
    }

    @Override
    public boolean isAlive(long entity) {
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

    /// Registers the engine, the only table listener, and tells it about every existing table.
    void tableListener(TableListener listener) {
        tables.listener(listener);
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

    private void checkAlive(long entity) {
        if (!records.isAlive(entity)) {
            throw new IllegalArgumentException("Entity " + entity + " is not alive");
        }
    }

    private static IllegalArgumentException notAComponent(Class<?> type) {
        return new IllegalArgumentException("Not a component type: " + type.getName());
    }
}
