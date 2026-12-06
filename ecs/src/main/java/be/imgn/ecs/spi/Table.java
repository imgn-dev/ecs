package be.imgn.ecs.spi;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.checkIndex;
import static java.util.Objects.requireNonNull;

import be.imgn.ecs.internal.IntIntMap;
import java.util.Arrays;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;

/// An archetype table: the entities that have exactly one set of components, stored by column, one row per entity.
///
/// A table holds the entity handles in [#entities()] and one array per stored member of each of its components.
/// Rows are dense: removing a row moves the last one into it. Generated systems read the size, the entities and the
/// columns; the methods documented as engine-only are public for the runtime alone.
///
/// @since 0.1.0
public final class Table {

    private static final int NO_TARGET = -1;

    // Column kinds as byte codes for copyValue: an enum switch is measurably slower there, the flush's hot path.
    private static final byte BOOLEAN_KIND = 0;
    private static final byte BYTE_KIND = 1;
    private static final byte SHORT_KIND = 2;
    private static final byte CHAR_KIND = 3;
    private static final byte INT_KIND = 4;
    private static final byte LONG_KIND = 5;
    private static final byte FLOAT_KIND = 6;
    private static final byte DOUBLE_KIND = 7;
    private static final byte REFERENCE_KIND = 8;

    private final int id;
    private final long[] mask;
    private final int[] firstColumn;
    private final int[] columnComponent;
    private final byte[] columnKinds;
    private final int[] referenceColumns;
    private Columns columns;
    private final IntIntMap addTargets = new IntIntMap();
    private final IntIntMap removeTargets = new IntIntMap();
    private long[] entities;
    private int size;

    /// Creates an empty table; engine-only.
    ///
    /// The columns follow the components in ascending id order, each component's in layout order. Reference columns
    /// are created by their descriptor, so their runtime type is the member's array type.
    ///
    /// @param id the table's id in its world
    /// @param descriptors the world's descriptors, indexed by component id
    /// @param components the ids of the table's components, strictly ascending
    /// @param capacity the initial number of rows the arrays hold
    /// @throws NullPointerException if `descriptors`, one of its elements or `components` is `null`
    /// @throws IllegalArgumentException if `id` is negative, `capacity` is not positive, or `components` is not
    /// strictly ascending
    /// @throws IndexOutOfBoundsException if a component id is not an index of `descriptors`
    /// @since 0.1.0
    public Table(int id, ComponentDescriptor[] descriptors, int[] components, int capacity) {
        checkArgument(id >= 0, "id must not be negative");
        checkArgument(capacity > 0, "capacity must be positive");
        this.id = id;
        mask = new long[(descriptors.length + Long.SIZE - 1) / Long.SIZE];
        firstColumn = new int[descriptors.length];
        Arrays.fill(firstColumn, -1);
        var columnCount = 0;
        var previous = -1;
        for (var component : components) {
            checkIndex(component, descriptors.length);
            checkArgument(component > previous, "components must be strictly ascending");
            previous = component;
            mask[component / Long.SIZE] |= 1L << component;
            firstColumn[component] = columnCount;
            columnCount += requireNonNull(descriptors[component], "descriptors contains null")
                    .columnCount();
        }
        columnComponent = new int[columnCount];
        columnKinds = new byte[columnCount];
        var arrays = new Object[columnCount];
        for (var component : components) {
            var descriptor = descriptors[component];
            for (var c = 0; c < descriptor.columnCount(); c++) {
                var column = firstColumn[component] + c;
                columnComponent[column] = component;
                columnKinds[column] = kindCode(descriptor.kind(c));
                arrays[column] = newColumn(descriptor, c, capacity);
            }
        }
        columns = new Columns(arrays);
        referenceColumns = IntStream.range(0, columnCount)
                .filter(column -> arrays[column] instanceof Object[])
                .toArray();
        entities = new long[capacity];
    }

    /// Returns the table's id in its world.
    ///
    /// @return the table's id
    /// @since 0.1.0
    public int id() {
        return id;
    }

    /// Returns the number of rows.
    ///
    /// @return the number of entities in the table
    /// @since 0.1.0
    public int size() {
        return size;
    }

    /// Returns the number of rows the arrays hold before they grow.
    ///
    /// @return the capacity
    /// @since 0.1.0
    public int capacity() {
        return entities.length;
    }

    /// Returns the entity handles, one per row; elements from [#size()] on are not rows.
    ///
    /// The array is replaced when the table grows: read it again after a structural change.
    ///
    /// @return the entities column
    /// @since 0.1.0
    public long[] entities() {
        return entities;
    }

    /// Tells whether the table holds a component.
    ///
    /// @param componentId the component's id
    /// @return `true` if every entity of the table has the component
    /// @throws IndexOutOfBoundsException if `componentId` is not a component id of the world
    /// @since 0.1.0
    public boolean contains(int componentId) {
        return firstColumn[componentId] >= 0;
    }

    /// Tells whether the table matches an aspect; engine-only.
    ///
    /// The sets are bit masks over component ids, of the world's mask length.
    ///
    /// @param all the components the table must all hold
    /// @param none the components the table must not hold
    /// @param any the components of which the table must hold one, or `null` if there is no such requirement
    /// @return `true` if the table holds every component of `all`, none of `none`, and one of `any` if not `null`
    /// @throws NullPointerException if `all` or `none` is `null`
    /// @throws IllegalArgumentException if a mask's length differs from the world's
    /// @since 0.1.0
    public boolean matches(long[] all, long[] none, long @Nullable [] any) {
        checkArgument(
                all.length == mask.length && none.length == mask.length && (any == null || any.length == mask.length),
                "mask length differs from the world's");
        var anyHeld = any == null;
        for (var i = 0; i < mask.length; i++) {
            var held = mask[i];
            if ((held & all[i]) != all[i] || (held & none[i]) != 0) {
                return false;
            }
            if (any != null && (held & any[i]) != 0) {
                anyHeld = true;
            }
        }
        return anyHeld;
    }

    /// Returns a component's first column in this table.
    ///
    /// @param componentId the component's id
    /// @return the index of the component's first column, or `-1` if the table does not hold it
    /// @throws IndexOutOfBoundsException if `componentId` is not a component id of the world
    /// @since 0.1.0
    public int column(int componentId) {
        return firstColumn[componentId];
    }

    /// Returns a `boolean` column.
    ///
    /// @param column the column's index
    /// @return the column's array
    /// @throws ClassCastException if the column is not a `boolean` column
    /// @since 0.1.0
    public boolean[] booleans(int column) {
        return (boolean[]) columns.arrays()[column];
    }

    /// Returns a `byte` column.
    ///
    /// @param column the column's index
    /// @return the column's array
    /// @throws ClassCastException if the column is not a `byte` column
    /// @since 0.1.0
    public byte[] bytes(int column) {
        return (byte[]) columns.arrays()[column];
    }

    /// Returns a `short` column.
    ///
    /// @param column the column's index
    /// @return the column's array
    /// @throws ClassCastException if the column is not a `short` column
    /// @since 0.1.0
    public short[] shorts(int column) {
        return (short[]) columns.arrays()[column];
    }

    /// Returns a `char` column.
    ///
    /// @param column the column's index
    /// @return the column's array
    /// @throws ClassCastException if the column is not a `char` column
    /// @since 0.1.0
    public char[] chars(int column) {
        return (char[]) columns.arrays()[column];
    }

    /// Returns an `int` column.
    ///
    /// @param column the column's index
    /// @return the column's array
    /// @throws ClassCastException if the column is not an `int` column
    /// @since 0.1.0
    public int[] ints(int column) {
        return (int[]) columns.arrays()[column];
    }

    /// Returns a `long` column.
    ///
    /// @param column the column's index
    /// @return the column's array
    /// @throws ClassCastException if the column is not a `long` column
    /// @since 0.1.0
    public long[] longs(int column) {
        return (long[]) columns.arrays()[column];
    }

    /// Returns a `float` column.
    ///
    /// @param column the column's index
    /// @return the column's array
    /// @throws ClassCastException if the column is not a `float` column
    /// @since 0.1.0
    public float[] floats(int column) {
        return (float[]) columns.arrays()[column];
    }

    /// Returns a `double` column.
    ///
    /// @param column the column's index
    /// @return the column's array
    /// @throws ClassCastException if the column is not a `double` column
    /// @since 0.1.0
    public double[] doubles(int column) {
        return (double[]) columns.arrays()[column];
    }

    /// Returns a reference column, whose runtime type is the member's array type (`String[]`, `List<?>[]`), so
    /// generated code casts it to that type.
    ///
    /// @param column the column's index
    /// @return the column's array
    /// @throws ClassCastException if the column is a primitive column
    /// @since 0.1.0
    public Object[] references(int column) {
        return (Object[]) columns.arrays()[column];
    }

    /// Appends a row for an entity, growing the arrays when full; engine-only. The row's cells are left for the
    /// caller to fill.
    ///
    /// @param entity the entity's handle
    /// @return the new row
    /// @since 0.1.0
    public int append(long entity) {
        if (size == entities.length) {
            grow();
        }
        entities[size] = entity;
        return size++;
    }

    /// Returns the holder of the column arrays as they are now; a new holder replaces it whenever the arrays are
    /// replaced (growth, trimming).
    ///
    /// @return the current holder
    /// @since 0.1.0
    public Columns columns() {
        return columns;
    }

    /// Copies a row's cells to a row of another table, for every component both tables hold; engine-only.
    ///
    /// @param row the row in this table
    /// @param target the other table, of the same world
    /// @param targetRow the row in the other table
    /// @throws NullPointerException if `target` is `null`
    /// @throws IndexOutOfBoundsException if a row is not a row of its table
    /// @since 0.1.0
    public void moveRow(int row, Table target, int targetRow) {
        checkIndex(row, size);
        checkIndex(targetRow, target.size);
        var arrays = columns.arrays();
        var targetArrays = target.columns.arrays();
        for (var column = 0; column < arrays.length; column++) {
            var component = columnComponent[column];
            var targetFirst = target.firstColumn[component];
            if (targetFirst >= 0) {
                var targetColumn = targetFirst + column - firstColumn[component];
                copyValue(columnKinds[column], arrays[column], row, targetArrays[targetColumn], targetRow);
            }
        }
    }

    /// Removes a row by moving the last row into it; engine-only. The vacated reference cells are cleared, so the
    /// table keeps no reference to removed values.
    ///
    /// @param row the row to remove
    /// @return the handle of the entity moved into `row`, whose record the caller updates, or `0L` if `row` was the
    /// last row
    /// @throws IndexOutOfBoundsException if `row` is not a row of the table
    /// @since 0.1.0
    public long swapRemove(int row) {
        checkIndex(row, size);
        var arrays = columns.arrays();
        var last = --size;
        var moved = 0L;
        if (row != last) {
            for (var column = 0; column < arrays.length; column++) {
                copyValue(columnKinds[column], arrays[column], last, arrays[column], row);
            }
            moved = entities[last];
            entities[row] = moved;
        }
        for (var column : referenceColumns) {
            ((Object[]) arrays[column])[last] = null;
        }
        entities[last] = 0L;
        return moved;
    }

    /// Doubles the capacity of every array, keeping the rows; engine-only. Reference columns keep their runtime
    /// type, and the arrays get a new [Columns] holder.
    ///
    /// @since 0.1.0
    public void grow() {
        resize(entities.length * 2);
    }

    /// Copies one component's cells from a row of another table holding it into a row of this one; engine-only.
    ///
    /// @param componentId the component's id
    /// @param row the row in this table
    /// @param from the other table, of the same world
    /// @param fromRow the row in the other table
    /// @throws NullPointerException if `from` is `null`
    /// @throws IllegalArgumentException if one of the tables does not hold the component
    /// @throws IndexOutOfBoundsException if a row is not a row of its table, or if `componentId` is not a component
    /// id of the world
    /// @since 0.1.0
    public void copyComponent(int componentId, int row, Table from, int fromRow) {
        checkIndex(row, size);
        checkIndex(fromRow, from.size);
        var first = firstColumn[componentId];
        var fromFirst = from.firstColumn[componentId];
        checkArgument(first >= 0 && fromFirst >= 0, "both tables must hold the component");
        var arrays = columns.arrays();
        var fromArrays = from.columns.arrays();
        for (var column = first; column < arrays.length && columnComponent[column] == componentId; column++) {
            copyValue(columnKinds[column], fromArrays[fromFirst + column - first], fromRow, arrays[column], row);
        }
    }

    /// Copies a cell of another table into a cell of this one; engine-only. The flush copies a buffered value this
    /// way, cell by cell, through the columns it looked up once for a run of operations.
    ///
    /// @param row the row in this table
    /// @param column the column in this table
    /// @param from the other table, of the same world
    /// @param fromRow the row in the other table
    /// @param fromColumn the column in the other table, of the same kind as `column`
    /// @throws NullPointerException if `from` is `null`
    /// @throws IndexOutOfBoundsException if a row or a column is not one of its table
    /// @throws ClassCastException if the columns differ in kind
    /// @throws ArrayStoreException if the other cell's value does not fit this column
    /// @since 0.1.0
    public void copyCell(int row, int column, Table from, int fromRow, int fromColumn) {
        checkIndex(row, size);
        checkIndex(fromRow, from.size);
        copyValue(
                from.columnKinds[fromColumn],
                from.columns.arrays()[fromColumn],
                fromRow,
                columns.arrays()[column],
                row);
    }

    /// Removes every row, keeping the capacity; engine-only. The reference cells are cleared, so the table keeps no
    /// reference to removed values.
    ///
    /// @since 0.1.0
    public void clear() {
        var arrays = columns.arrays();
        for (var column : referenceColumns) {
            Arrays.fill((Object[]) arrays[column], 0, size, null);
        }
        Arrays.fill(entities, 0, size, 0L);
        size = 0;
    }

    /// Shrinks the capacity of every array to the number of rows, or to one row if the table is empty; engine-only.
    /// Reference columns keep their runtime type; when the capacity changes, the arrays get a new [Columns] holder.
    ///
    /// @since 0.1.0
    public void trim() {
        var capacity = Math.max(size, 1);
        if (capacity != entities.length) {
            resize(capacity);
        }
    }

    /// Returns the cached table reached by adding a component to this one; engine-only.
    ///
    /// @param componentId the added component's id
    /// @return the target table's id, or `-1` if the transition is not cached yet
    /// @since 0.1.0
    public int addTarget(int componentId) {
        return addTargets.getOrDefault(componentId, NO_TARGET);
    }

    /// Caches the table reached by adding a component to this one; engine-only.
    ///
    /// @param componentId the added component's id
    /// @param tableId the target table's id
    /// @since 0.1.0
    public void cacheAddTarget(int componentId, int tableId) {
        addTargets.put(componentId, tableId);
    }

    /// Returns the cached table reached by removing a component from this one; engine-only.
    ///
    /// @param componentId the removed component's id
    /// @return the target table's id, or `-1` if the transition is not cached yet
    /// @since 0.1.0
    public int removeTarget(int componentId) {
        return removeTargets.getOrDefault(componentId, NO_TARGET);
    }

    /// Caches the table reached by removing a component from this one; engine-only.
    ///
    /// @param componentId the removed component's id
    /// @param tableId the target table's id
    /// @since 0.1.0
    public void cacheRemoveTarget(int componentId, int tableId) {
        removeTargets.put(componentId, tableId);
    }

    private static Object newColumn(ComponentDescriptor descriptor, int column, int capacity) {
        return switch (descriptor.kind(column)) {
            case BOOLEAN -> new boolean[capacity];
            case BYTE -> new byte[capacity];
            case SHORT -> new short[capacity];
            case CHAR -> new char[capacity];
            case INT -> new int[capacity];
            case LONG -> new long[capacity];
            case FLOAT -> new float[capacity];
            case DOUBLE -> new double[capacity];
            case REFERENCE -> descriptor.newReferenceColumn(column, capacity);
        };
    }

    private static byte kindCode(ColumnKind kind) {
        return switch (kind) {
            case BOOLEAN -> BOOLEAN_KIND;
            case BYTE -> BYTE_KIND;
            case SHORT -> SHORT_KIND;
            case CHAR -> CHAR_KIND;
            case INT -> INT_KIND;
            case LONG -> LONG_KIND;
            case FLOAT -> FLOAT_KIND;
            case DOUBLE -> DOUBLE_KIND;
            case REFERENCE -> REFERENCE_KIND;
        };
    }

    // A typed store per kind: System.arraycopy on an Object-typed array takes the generic stub, several times slower
    // for a single cell.
    private static void copyValue(byte kind, Object from, int fromRow, Object to, int toRow) {
        switch (kind) {
            case BOOLEAN_KIND -> ((boolean[]) to)[toRow] = ((boolean[]) from)[fromRow];
            case BYTE_KIND -> ((byte[]) to)[toRow] = ((byte[]) from)[fromRow];
            case SHORT_KIND -> ((short[]) to)[toRow] = ((short[]) from)[fromRow];
            case CHAR_KIND -> ((char[]) to)[toRow] = ((char[]) from)[fromRow];
            case INT_KIND -> ((int[]) to)[toRow] = ((int[]) from)[fromRow];
            case LONG_KIND -> ((long[]) to)[toRow] = ((long[]) from)[fromRow];
            case FLOAT_KIND -> ((float[]) to)[toRow] = ((float[]) from)[fromRow];
            case DOUBLE_KIND -> ((double[]) to)[toRow] = ((double[]) from)[fromRow];
            // REFERENCE_KIND: the member array type is unknown here, and the value comes from an array of that type.
            default -> ((Object[]) to)[toRow] = ((Object[]) from)[fromRow];
        }
    }

    // Copies every array to a new capacity under a new holder, so that cached holders no longer match.
    private void resize(int capacity) {
        entities = Arrays.copyOf(entities, capacity);
        var arrays = columns.arrays();
        var resized = new Object[arrays.length];
        for (var column = 0; column < arrays.length; column++) {
            resized[column] = copyOf(arrays[column], capacity);
        }
        columns = new Columns(resized);
    }

    private static Object copyOf(Object column, int capacity) {
        return switch (column) {
            case boolean[] array -> Arrays.copyOf(array, capacity);
            case byte[] array -> Arrays.copyOf(array, capacity);
            case short[] array -> Arrays.copyOf(array, capacity);
            case char[] array -> Arrays.copyOf(array, capacity);
            case int[] array -> Arrays.copyOf(array, capacity);
            case long[] array -> Arrays.copyOf(array, capacity);
            case float[] array -> Arrays.copyOf(array, capacity);
            case double[] array -> Arrays.copyOf(array, capacity);
            case Object[] array -> Arrays.copyOf(array, capacity);
            default ->
                throw new IllegalStateException(
                        "Not a column: " + column.getClass().getName());
        };
    }
}
