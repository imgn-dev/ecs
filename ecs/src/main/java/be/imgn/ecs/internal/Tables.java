package be.imgn.ecs.internal;

import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.Table;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/// The tables of a world, the id of each being its position, with the empty table (no component) as the root.
///
/// Transitions are cached in the tables; the map of component sets is consulted only on a cache miss, that is when
/// a combination is reached from a table for the first time.
///
/// Its listeners, the engine and every query, test each table once, when it is created or when they register.
final class Tables {

    private static final int INITIAL_CAPACITY = 16;

    private final ComponentDescriptor[] descriptors;
    private final Map<BitSet, Table> byComponents = new HashMap<>();
    private Table[] tables = new Table[INITIAL_CAPACITY];
    private int count;
    private final List<TableListener> listeners = new ArrayList<>();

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

    /// Returns the table of a component set, created, registered and matched if missing; reads and fills no
    /// transition cache.
    Table forComponents(BitSet components) {
        return find((BitSet) components.clone());
    }

    /// Registers a listener and tells it about every existing table; it is told about every later one on creation.
    void listen(TableListener listener) {
        listeners.add(listener);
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
        for (var i = 0; i < listeners.size(); i++) {
            listeners.get(i).tableCreated(table);
        }
        return table;
    }
}
