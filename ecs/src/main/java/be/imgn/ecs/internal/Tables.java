package be.imgn.ecs.internal;

import static be.imgn.gaia.core.base.Preconditions.checkState;

import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.Table;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/// The tables of a world, the id of each being its position, with the empty table (no component) as the root.
///
/// Transitions are cached in the tables; the map of component sets is consulted only on a cache miss, that is when a
/// combination is reached from a table for the first time.
final class Tables {

    private static final int INITIAL_CAPACITY = 16;

    private final ComponentDescriptor[] descriptors;
    private final Map<BitSet, Table> byComponents = new HashMap<>();
    private Table[] tables = new Table[INITIAL_CAPACITY];
    private int count;
    private @Nullable TableListener listener;

    Tables(ComponentDescriptor[] descriptors) {
        this.descriptors = descriptors;
        find(new BitSet());
    }

    Table root() {
        return tables[0];
    }

    Table get(int id) {
        return tables[id];
    }

    int count() {
        return count;
    }

    /// Returns the table reached by adding a component to a table that does not hold it.
    Table withComponent(Table from, int componentId) {
        var cached = from.addTarget(componentId);
        if (cached >= 0) {
            return tables[cached];
        }
        var components = componentsOf(from);
        components.set(componentId);
        var target = find(components);
        from.cacheAddTarget(componentId, target.id());
        return target;
    }

    /// Returns the table reached by removing a component from a table that holds it.
    Table withoutComponent(Table from, int componentId) {
        var cached = from.removeTarget(componentId);
        if (cached >= 0) {
            return tables[cached];
        }
        var components = componentsOf(from);
        components.clear(componentId);
        var target = find(components);
        from.cacheRemoveTarget(componentId, target.id());
        return target;
    }

    /// Registers the only listener and tells it about every existing table.
    void listener(TableListener listener) {
        checkState(this.listener == null, "The world already has a table listener");
        this.listener = listener;
        for (var id = 0; id < count; id++) {
            listener.tableCreated(tables[id]);
        }
    }

    private BitSet componentsOf(Table table) {
        var components = new BitSet(descriptors.length);
        for (var id = 0; id < descriptors.length; id++) {
            if (table.contains(id)) {
                components.set(id);
            }
        }
        return components;
    }

    private Table find(BitSet components) {
        var existing = byComponents.get(components);
        if (existing != null) {
            return existing;
        }
        var table = new Table(count, descriptors, components.stream().toArray(), INITIAL_CAPACITY);
        if (count == tables.length) {
            tables = Arrays.copyOf(tables, count * 2);
        }
        tables[count++] = table;
        byComponents.put(components, table);
        if (listener != null) {
            listener.tableCreated(table);
        }
        return table;
    }
}
