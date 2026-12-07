package be.imgn.ecs.benchmarks;

import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.Table;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/// The hand-written storage of the milestone 8 to 10 baselines, laid out as the engine's world: entity records
/// (generation, table and row per index, freed indices recycled last in first out, so it issues the engine's handles
/// for the same operations) over archetype tables of the engine's own [Table] type, so the baselines move and copy the
/// same arrays as the engine. Transitions between tables are cached in the tables, as the engine caches them.
public final class HandWorld {

    private static final int INITIAL_CAPACITY = 1024;
    private static final int INITIAL_TABLES = 16;

    private final ComponentDescriptor[] descriptors;
    private final Map<Long, Table> byMask = new HashMap<>();
    private Table[] tables = new Table[INITIAL_TABLES];
    private int tableCount;
    private int[] generations = new int[INITIAL_CAPACITY];
    private int[] tableOf = new int[INITIAL_CAPACITY];
    private int[] rows = new int[INITIAL_CAPACITY];
    private int[] free = new int[INITIAL_CAPACITY];
    private int freeCount;
    private int issued;

    /// Creates an empty world over components 0 to `descriptors.length - 1`.
    ///
    /// @param descriptors the components' descriptors, by component id
    public HandWorld(ComponentDescriptor... descriptors) {
        this.descriptors = descriptors.clone();
        table(0L);
    }

    /// Returns the table of a set of components, created on first use.
    ///
    /// @param mask one bit per component id
    /// @return the table
    public Table table(long mask) {
        var table = byMask.get(mask);
        if (table == null) {
            table = new Table(tableCount, descriptors, components(mask), INITIAL_CAPACITY);
            if (tableCount == tables.length) {
                tables = Arrays.copyOf(tables, tableCount * 2);
            }
            tables[tableCount++] = table;
            byMask.put(mask, table);
        }
        return table;
    }

    /// Creates a table of a set of components that holds no entity of this world: a side buffer, as the engine's
    /// capture of removed values.
    ///
    /// @param mask one bit per component id
    /// @return the table
    public Table detached(long mask) {
        return new Table(0, descriptors, components(mask), INITIAL_CAPACITY);
    }

    /// Returns the world's tables, in creation order.
    ///
    /// @return a copy of the tables
    public Table[] tables() {
        return Arrays.copyOf(tables, tableCount);
    }

    /// Returns the table an entity's row is in.
    ///
    /// @param entity a live entity
    /// @return its table
    public Table tableOf(long entity) {
        return tables[tableOf[(int) entity]];
    }

    /// Returns an entity's row.
    ///
    /// @param entity a live entity
    /// @return its row in its table
    public int rowOf(long entity) {
        return rows[(int) entity];
    }

    /// Returns whether a handle names a live entity.
    ///
    /// @param entity a handle
    /// @return whether its index is issued and its generation current
    public boolean alive(long entity) {
        var index = (int) entity;
        return index < issued && generations[index] == (int) (entity >>> Integer.SIZE) && tableOf[index] >= 0;
    }

    /// Creates an entity straight in a table; its row is the table's last, its cells left for the caller to fill.
    ///
    /// @param table the entity's table
    /// @return the entity's handle
    public long create(Table table) {
        int index;
        if (freeCount > 0) {
            index = free[--freeCount];
        } else {
            if (issued == generations.length) {
                grow();
            }
            index = issued++;
            generations[index] = 1;
        }
        var entity = (long) generations[index] << Integer.SIZE | index;
        tableOf[index] = table.id();
        rows[index] = table.append(entity);
        return entity;
    }

    /// Destroys a live entity: its row is removed by moving the last row into it, and its index freed for the next
    /// generation.
    ///
    /// @param entity a live entity
    public void destroy(long entity) {
        var index = (int) entity;
        var row = rows[index];
        var moved = tables[tableOf[index]].swapRemove(row);
        if (moved != 0L) {
            rows[(int) moved] = row;
        }
        generations[index]++;
        tableOf[index] = -1;
        free[freeCount++] = index;
    }

    /// Moves a live entity to another table, copying the components both hold, through the cached transition when
    /// `component` is set, as the engine's adds and removes do.
    ///
    /// @param entity a live entity
    /// @param target the table it moves to
    /// @return its row there, whose other cells the caller fills
    public int move(long entity, Table target) {
        var index = (int) entity;
        var source = tables[tableOf[index]];
        var targetRow = target.append(entity);
        var row = rows[index];
        source.moveRow(row, target, targetRow);
        var moved = source.swapRemove(row);
        if (moved != 0L) {
            rows[(int) moved] = row;
        }
        tableOf[index] = target.id();
        rows[index] = targetRow;
        return targetRow;
    }

    /// Returns the table reached by adding a component to a table, through the transition cached in it.
    ///
    /// @param from the table
    /// @param component the component's id
    /// @param mask the target's components, one bit per id
    /// @return the target table
    public Table added(Table from, int component, long mask) {
        var target = from.addTarget(component);
        if (target < 0) {
            target = table(mask).id();
            from.cacheAddTarget(component, target);
        }
        return tables[target];
    }

    /// Returns the table reached by removing a component from a table, through the transition cached in it.
    ///
    /// @param from the table
    /// @param component the component's id
    /// @param mask the target's components, one bit per id
    /// @return the target table
    public Table removed(Table from, int component, long mask) {
        var target = from.removeTarget(component);
        if (target < 0) {
            target = table(mask).id();
            from.cacheRemoveTarget(component, target);
        }
        return tables[target];
    }

    private static int[] components(long mask) {
        var components = new int[Long.bitCount(mask)];
        for (int id = 0, i = 0; id < Long.SIZE; id++) {
            if ((mask >>> id & 1) != 0) {
                components[i++] = id;
            }
        }
        return components;
    }

    private void grow() {
        var capacity = generations.length * 2;
        generations = Arrays.copyOf(generations, capacity);
        tableOf = Arrays.copyOf(tableOf, capacity);
        rows = Arrays.copyOf(rows, capacity);
        free = Arrays.copyOf(free, capacity);
    }
}
