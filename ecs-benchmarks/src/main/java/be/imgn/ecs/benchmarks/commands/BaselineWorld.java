package be.imgn.ecs.benchmarks.commands;

import java.util.Arrays;

/// The hand-written storage of `CommandsBenchmark`'s baselines, laid out as the engine's world: entity records
/// (generation, table and row per index, freed indices recycled last in first out, so it issues the engine's
/// handles for the same operations) and the archetype tables of `Position`, `Velocity`, `Health` and `Enemy`.
final class BaselineWorld {
    static final int POSITION = 0;
    static final int VELOCITY = 1;
    static final int HEALTH = 2;
    static final int ENEMY = 3;
    static final int COMPONENTS = 4;

    private static final int INITIAL_CAPACITY = 16;

    private final BaselineTable[] byComponents = new BaselineTable[1 << COMPONENTS];
    private BaselineTable[] tables = new BaselineTable[INITIAL_CAPACITY];
    private int tableCount;
    private int[] generations = new int[INITIAL_CAPACITY];
    private int[] tableOf = new int[INITIAL_CAPACITY];
    private int[] rows = new int[INITIAL_CAPACITY];
    private int[] free = new int[INITIAL_CAPACITY];
    private int freeCount;
    private int issued;

    BaselineWorld() {
        table(0);
    }

    /// The number of columns of a component: two `float`s for `Position` and `Velocity`, one `int` for `Health`,
    /// none for the tag.
    static int columnCount(int component) {
        return switch (component) {
            case POSITION, VELOCITY -> 2;
            case HEALTH -> 1;
            default -> 0;
        };
    }

    /// The table of a set of components, created on first use.
    ///
    /// @param components one bit per component id
    BaselineTable table(int components) {
        var table = byComponents[components];
        if (table == null) {
            table = new BaselineTable(tableCount, components);
            if (tableCount == tables.length) {
                tables = Arrays.copyOf(tables, tableCount * 2);
            }
            tables[tableCount++] = table;
            byComponents[components] = table;
        }
        return table;
    }

    /// The tables holding every component of a set, in id order, as the engine matches them to a system.
    BaselineTable[] matching(int components) {
        return Arrays.stream(tables, 0, tableCount)
                .filter(table -> (table.components() & components) == components)
                .toArray(BaselineTable[]::new);
    }

    BaselineTable[] tables() {
        return Arrays.copyOf(tables, tableCount);
    }

    BaselineTable tableOf(long entity) {
        return tables[tableOf[(int) entity]];
    }

    int rowOf(long entity) {
        return rows[(int) entity];
    }

    /// The table without components.
    BaselineTable root() {
        return tables[0];
    }

    /// The table reached by adding a component to a table that does not hold it, through the cached transition,
    /// created and cached on first use.
    BaselineTable withComponent(BaselineTable from, int component) {
        var targetId = from.addTarget(component);
        if (targetId < 0) {
            targetId = table(from.components() | 1 << component).id();
            from.cacheAddTarget(component, targetId);
        }
        return tables[targetId];
    }

    /// Creates an entity in the table without components.
    long create() {
        return create(tables[0]);
    }

    /// Creates an entity straight in a table; its row is the table's last, its cells left for the caller to fill.
    long create(BaselineTable table) {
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

    /// Destroys a live entity and frees its index for the next generation.
    void destroy(long entity) {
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

    /// Moves a live entity to the table holding one more component, and returns its row there, whose cells of that
    /// component the caller fills.
    int add(long entity, int component) {
        var index = (int) entity;
        var source = tables[tableOf[index]];
        var target = withComponent(source, component);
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

    private void grow() {
        var capacity = generations.length * 2;
        generations = Arrays.copyOf(generations, capacity);
        tableOf = Arrays.copyOf(tableOf, capacity);
        rows = Arrays.copyOf(rows, capacity);
        free = Arrays.copyOf(free, capacity);
    }
}
