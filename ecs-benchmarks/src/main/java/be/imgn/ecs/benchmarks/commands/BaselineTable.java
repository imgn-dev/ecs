package be.imgn.ecs.benchmarks.commands;

import java.util.Arrays;

/// A hand-written archetype table of [BaselineWorld], laid out as the engine's: the entities, then one array per
/// stored member, by component id; rows dense, removed by moving the last row into them; arrays doubling when full.
final class BaselineTable {
    private static final int INITIAL_CAPACITY = 16;
    private static final int NONE = -1;
    // Column kinds as byte codes for copyCell, as the engine's tables keep theirs.
    private static final byte INT_KIND = 0;
    private static final byte FLOAT_KIND = 1;

    private final int id;
    private final int components;
    private final int[] firstColumn = new int[BaselineWorld.COMPONENTS];
    private final int[] columnComponent;
    private final byte[] columnKinds;
    private final Object[] columns;
    private final int[] addTargets = new int[BaselineWorld.COMPONENTS];
    private long[] entities = new long[INITIAL_CAPACITY];
    private int size;

    /// Creates an empty table.
    ///
    /// @param id the table's id in its world
    /// @param components the table's components, one bit per component id
    BaselineTable(int id, int components) {
        this.id = id;
        this.components = components;
        Arrays.fill(firstColumn, NONE);
        Arrays.fill(addTargets, NONE);
        var count = 0;
        for (var component = 0; component < BaselineWorld.COMPONENTS; component++) {
            if (holds(component)) {
                firstColumn[component] = count;
                count += BaselineWorld.columnCount(component);
            }
        }
        columnComponent = new int[count];
        columnKinds = new byte[count];
        columns = new Object[count];
        for (var component = 0; component < BaselineWorld.COMPONENTS; component++) {
            for (var c = 0; holds(component) && c < BaselineWorld.columnCount(component); c++) {
                var column = firstColumn[component] + c;
                columnComponent[column] = component;
                if (component == BaselineWorld.HEALTH) {
                    columnKinds[column] = INT_KIND;
                    columns[column] = new int[INITIAL_CAPACITY];
                } else {
                    columnKinds[column] = FLOAT_KIND;
                    columns[column] = new float[INITIAL_CAPACITY];
                }
            }
        }
    }

    int id() {
        return id;
    }

    /// The table's components, one bit per component id.
    int components() {
        return components;
    }

    boolean holds(int component) {
        return (components >>> component & 1) != 0;
    }

    int size() {
        return size;
    }

    long[] entities() {
        return entities;
    }

    /// The component's first column, or `-1` if the table does not hold it.
    int column(int component) {
        return firstColumn[component];
    }

    float[] floats(int column) {
        return (float[]) columns[column];
    }

    int[] ints(int column) {
        return (int[]) columns[column];
    }

    /// The cached id of the table reached by adding a component, or `-1` before the first such move.
    int addTarget(int component) {
        return addTargets[component];
    }

    void cacheAddTarget(int component, int table) {
        addTargets[component] = table;
    }

    /// Appends a row for an entity, its cells left for the caller to fill.
    int append(long entity) {
        if (size == entities.length) {
            grow();
        }
        entities[size] = entity;
        return size++;
    }

    /// Copies a row's cells into a row of another table, for every component both hold, each column looked up in
    /// the target.
    void moveRow(int row, BaselineTable target, int targetRow) {
        for (var column = 0; column < columns.length; column++) {
            var component = columnComponent[column];
            var targetFirst = target.firstColumn[component];
            if (targetFirst >= 0) {
                var targetColumn = targetFirst + column - firstColumn[component];
                copyCell(columnKinds[column], columns[column], row, target.columns[targetColumn], targetRow);
            }
        }
    }

    /// Removes a row by moving the last one into it; returns the moved entity, or `0L` if `row` was the last.
    long swapRemove(int row) {
        var last = --size;
        var moved = 0L;
        if (row != last) {
            for (var column = 0; column < columns.length; column++) {
                copyCell(columnKinds[column], columns[column], last, columns[column], row);
            }
            moved = entities[last];
            entities[row] = moved;
        }
        entities[last] = 0L;
        return moved;
    }

    // A typed store per kind: System.arraycopy on an Object-typed array takes the generic stub, several times slower
    // for a single cell.
    private static void copyCell(byte kind, Object from, int fromRow, Object to, int toRow) {
        if (kind == INT_KIND) {
            ((int[]) to)[toRow] = ((int[]) from)[fromRow];
        } else {
            ((float[]) to)[toRow] = ((float[]) from)[fromRow];
        }
    }

    private void grow() {
        var capacity = entities.length * 2;
        entities = Arrays.copyOf(entities, capacity);
        for (var column = 0; column < columns.length; column++) {
            columns[column] = switch (columns[column]) {
                case int[] array -> Arrays.copyOf(array, capacity);
                case float[] array -> Arrays.copyOf(array, capacity);
                default -> throw new IllegalStateException("Not a column");
            };
        }
    }
}
