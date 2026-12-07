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
    private static final int[] NONE = {};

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
    // The rows the arrays hold before they grow; each array is longer by the reserve, rows never written, so arrays
    // allocated next to each other never share a written cache line.
    private int limit;
    private final int reserve;
    // The components this table tracks, in the order tracking began, and their latest stamps, indexed by component
    // id, allocated with the first one.
    private int[] tracked = NONE;
    private int @Nullable [] latest;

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
        this(id, descriptors, components, capacity, 0);
    }

    /// Creates an empty table whose arrays keep a reserve of rows past their capacity, never written; engine-only, for
    /// buffers written by several threads at once, whose arrays then never share a written cache line.
    ///
    /// @param id the table's id in its world
    /// @param descriptors the world's descriptors, indexed by component id
    /// @param components the ids of the table's components, strictly ascending
    /// @param capacity the initial number of rows the arrays hold
    /// @param reserve the number of rows past the capacity that are never written
    /// @throws NullPointerException if `descriptors`, one of its elements or `components` is `null`
    /// @throws IllegalArgumentException if `id` or `reserve` is negative, `capacity` is not positive, or
    /// `components` is not strictly ascending
    /// @throws IndexOutOfBoundsException if a component id is not an index of `descriptors`
    /// @since 0.1.0
    public Table(int id, ComponentDescriptor[] descriptors, int[] components, int capacity, int reserve) {
        checkArgument(reserve >= 0, "reserve must not be negative");
        this.reserve = reserve;
        limit = capacity;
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
                arrays[column] = newColumn(descriptor, c, capacity + reserve);
            }
        }
        columns = new Columns(arrays, null, null);
        referenceColumns = IntStream.range(0, columnCount)
                .filter(column -> arrays[column] instanceof Object[])
                .toArray();
        entities = new long[capacity + reserve];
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
        return limit;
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

    /// Appends a row for an entity, growing the arrays when full; engine-only. The row's field cells are left for
    /// the caller to fill; its stamp cells start at their component's latest stamp, so a reused row never keeps the
    /// stamps of the row it replaces.
    ///
    /// @param entity the entity's handle
    /// @return the new row
    /// @since 0.1.0
    public int append(long entity) {
        if (size == limit) {
            grow();
        }
        entities[size] = entity;
        if (tracked.length != 0) {
            initStamps(size);
        }
        return size++;
    }

    /// Returns the `changed` stamp column of a component.
    ///
    /// @param componentId the component's id
    /// @return the column, one stamp per row, or `null` if the table does not track the component or it is a tag
    /// @throws IndexOutOfBoundsException if the table tracks components and `componentId` is not a component id of
    /// the world
    /// @since 0.1.0
    public int @Nullable [] changedStamps(int componentId) {
        var changed = columns.changed();
        return changed == null ? null : changed[componentId];
    }

    /// Returns the `added` stamp column of a component.
    ///
    /// @param componentId the component's id
    /// @return the column, one stamp per row, or `null` if the table does not track the component
    /// @throws IndexOutOfBoundsException if the table tracks components and `componentId` is not a component id of
    /// the world
    /// @since 0.1.0
    public int @Nullable [] addedStamps(int componentId) {
        var added = columns.added();
        return added == null ? null : added[componentId];
    }

    /// Returns the latest stamp of a tracked component: never older than any of its row stamps in this table.
    ///
    /// @param componentId the component's id
    /// @return the latest stamp; undefined if the table does not track the component
    /// @since 0.1.0
    public int latestStamp(int componentId) {
        var latest = this.latest;
        return latest == null ? 0 : latest[componentId];
    }

    /// Raises the latest stamp of a tracked component to a stamp if it is newer; for a component the table does not
    /// track, the latest stamp stays undefined, and is never read.
    ///
    /// @param componentId the component's id
    /// @param stamp the stamp
    /// @since 0.1.0
    public void raiseLatestStamp(int componentId, int stamp) {
        var latest = this.latest;
        if (latest != null && Stamps.newer(stamp, latest[componentId])) {
            latest[componentId] = stamp;
        }
    }

    /// Tells whether the table tracks a component.
    ///
    /// @param componentId the component's id
    /// @return `true` if the table has stamp columns for it
    /// @since 0.1.0
    public boolean tracks(int componentId) {
        return addedStamps(componentId) != null;
    }

    /// Tells whether the table tracks any component.
    ///
    /// @return `true` if the table has stamp columns
    /// @since 0.1.0
    public boolean tracksAny() {
        return tracked.length != 0;
    }

    /// Starts tracking a component this table holds; engine-only. Its stamp columns, `added`, and `changed`
    /// unless it is a tag, are filled with a stamp, which also becomes its latest stamp; the arrays get a new
    /// [Columns] holder.
    /// Nothing happens if the table tracks it already.
    ///
    /// @param componentId the component's id
    /// @param fill the stamp of every existing row
    /// @throws IllegalArgumentException if the table does not hold the component
    /// @since 0.1.0
    public void track(int componentId, int fill) {
        checkArgument(contains(componentId), "the table does not hold the component");
        if (tracks(componentId)) {
            return;
        }
        var components = firstColumn.length;
        var changed = columns.changed();
        var added = columns.added();
        changed = changed == null ? new int[components][] : changed.clone();
        added = added == null ? new int[components][] : added.clone();
        var capacity = entities.length;
        var addedColumn = new int[capacity];
        Arrays.fill(addedColumn, fill);
        added[componentId] = addedColumn;
        if (isData(componentId)) {
            changed[componentId] = addedColumn.clone();
        }
        columns = new Columns(columns.arrays(), changed, added);
        if (latest == null) {
            latest = new int[components];
        }
        requireNonNull(latest)[componentId] = fill;
        tracked = Arrays.copyOf(tracked, tracked.length + 1);
        tracked[tracked.length - 1] = componentId;
    }

    /// Sets every stamp and latest stamp older than a floor to that floor, for the world's clamp; engine-only.
    ///
    /// @param floor the oldest stamp kept
    /// @since 0.1.0
    public void clampStamps(int floor) {
        var latest = this.latest;
        if (latest == null) {
            return;
        }
        var changed = requireNonNull(columns.changed());
        var added = requireNonNull(columns.added());
        for (var component : tracked) {
            clamp(changed[component], floor);
            clamp(added[component], floor);
            if (Stamps.newer(floor, latest[component])) {
                latest[component] = floor;
            }
        }
    }

    private void clamp(int @Nullable [] stamps, int floor) {
        if (stamps == null) {
            return;
        }
        for (var row = 0; row < size; row++) {
            if (Stamps.newer(floor, stamps[row])) {
                stamps[row] = floor;
            }
        }
    }

    // A component is data when it has a column: its first column is its own.
    private boolean isData(int componentId) {
        var first = firstColumn[componentId];
        return first < columnComponent.length && columnComponent[first] == componentId;
    }

    private void initStamps(int row) {
        var changed = requireNonNull(columns.changed());
        var added = requireNonNull(columns.added());
        var latest = requireNonNull(this.latest);
        for (var component : tracked) {
            var stamp = latest[component];
            requireNonNull(added[component])[row] = stamp;
            var column = changed[component];
            if (column != null) {
                column[row] = stamp;
            }
        }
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
        if (tracked.length != 0) {
            moveStamps(row, target, targetRow);
        }
    }

    // Tracking is per world, so a component both tables hold is tracked by both or by neither.
    private void moveStamps(int row, Table target, int targetRow) {
        var changed = requireNonNull(columns.changed());
        var added = requireNonNull(columns.added());
        var targetChanged = target.columns.changed();
        var targetAdded = target.columns.added();
        if (targetChanged == null || targetAdded == null) {
            return;
        }
        for (var component : tracked) {
            var targetAddedColumn = targetAdded[component];
            if (targetAddedColumn == null) {
                continue;
            }
            var stamp = requireNonNull(added[component])[row];
            targetAddedColumn[targetRow] = stamp;
            var changedColumn = changed[component];
            var targetChangedColumn = targetChanged[component];
            if (changedColumn != null && targetChangedColumn != null) {
                stamp = changedColumn[row];
                targetChangedColumn[targetRow] = stamp;
            }
            target.raiseLatestStamp(component, stamp);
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
            if (tracked.length != 0) {
                var changed = requireNonNull(columns.changed());
                var added = requireNonNull(columns.added());
                for (var component : tracked) {
                    var addedColumn = requireNonNull(added[component]);
                    addedColumn[row] = addedColumn[last];
                    var changedColumn = changed[component];
                    if (changedColumn != null) {
                        changedColumn[row] = changedColumn[last];
                    }
                }
            }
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
        resize(limit * 2);
    }

    /// Grows every array to hold at least a number of rows, keeping the rows; engine-only.
    ///
    /// @param rows the number of rows the arrays must hold before they grow
    /// @since 0.1.0
    public void ensureCapacity(int rows) {
        if (rows > limit) {
            resize(rows);
        }
    }

    /// Drops the rows from a size on, for a snapshot load that failed; engine-only. Their entity and reference
    /// cells are cleared, so the table keeps no reference to dropped values; rows appended later get fresh
    /// stamps.
    ///
    /// @param size the number of rows kept
    /// @throws IllegalArgumentException if `size` is negative or above the number of rows
    /// @since 0.1.0
    public void truncate(int size) {
        checkArgument(size >= 0 && size <= this.size, "size %s is outside [0, %s]", size, this.size);
        var arrays = columns.arrays();
        for (var column : referenceColumns) {
            Arrays.fill((Object[]) arrays[column], size, this.size, null);
        }
        Arrays.fill(entities, size, this.size, 0L);
        this.size = size;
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

    /// Copies every column's cell from a row of a table of the same components into a row of this one; engine-only.
    /// A spawn copies its template's row this way. The layouts are not compared: the caller guarantees both tables
    /// hold the same components. The entity cell and the stamp cells are the caller's.
    ///
    /// @param row the row in this table
    /// @param from the other table, of the same world and the same components
    /// @param fromRow the row in the other table
    /// @throws NullPointerException if `from` is `null`
    /// @throws IndexOutOfBoundsException if a row is not a row of its table
    /// @since 0.1.0
    public void copyRow(int row, Table from, int fromRow) {
        checkIndex(row, size);
        checkIndex(fromRow, from.size);
        var arrays = columns.arrays();
        var fromArrays = from.columns.arrays();
        for (var column = 0; column < arrays.length; column++) {
            copyValue(columnKinds[column], fromArrays[column], fromRow, arrays[column], row);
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
        if (capacity != limit) {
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
    private void resize(int rows) {
        limit = rows;
        var capacity = rows + reserve;
        entities = Arrays.copyOf(entities, capacity);
        var arrays = columns.arrays();
        var resized = new Object[arrays.length];
        for (var column = 0; column < arrays.length; column++) {
            resized[column] = copyOf(arrays[column], capacity);
        }
        columns = new Columns(resized, resize(columns.changed(), capacity), resize(columns.added(), capacity));
    }

    private static int @Nullable [] @Nullable [] resize(int @Nullable [] @Nullable [] stamps, int capacity) {
        if (stamps == null) {
            return null;
        }
        var resized = new int[stamps.length][];
        for (var component = 0; component < stamps.length; component++) {
            var column = stamps[component];
            if (column != null) {
                resized[component] = Arrays.copyOf(column, capacity);
            }
        }
        return resized;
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
