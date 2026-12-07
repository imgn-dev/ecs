package be.imgn.ecs.spi;

import static java.util.Objects.requireNonNull;

import java.util.Arrays;

/// The entities of one event in one round, which the engine hands to the observers of that event: for each, its
/// handle, the table its filters are tested against, and the row holding the values the observer reads.
///
/// For an addition or a creation, the values are the entity's current row: [#table(int)] is [#source(int)]. For a
/// removal or a destruction, they were captured before the change into a side table the engine keeps, never one of
/// the world's: [#source(int)] is the table the entity was in, [#table(int)] the side table.
///
/// The engine builds and reuses each batch; its arrays grow by doubling and keep their capacity.
///
/// @since 0.1.0
public final class EventBatch {

    private static final int INITIAL_CAPACITY = 16;

    private long[] entities = new long[INITIAL_CAPACITY];
    private int[] tableIds = new int[INITIAL_CAPACITY];
    private Table[] sources = new Table[INITIAL_CAPACITY];
    private Table[] tables = new Table[INITIAL_CAPACITY];
    private int[] rows = new int[INITIAL_CAPACITY];
    private int size;

    /// Creates an empty batch; engine-only.
    ///
    /// @since 0.1.0
    public EventBatch() {}

    /// Returns the number of entities.
    ///
    /// @return the number of entities in the batch
    /// @since 0.1.0
    public int size() {
        return size;
    }

    /// Returns an entity's handle. A removal or a destruction batch may hold dead handles.
    ///
    /// @param i the entity's index in the batch
    /// @return its handle
    /// @since 0.1.0
    public long entity(int i) {
        return entities[i];
    }

    /// Returns the id of [#source(int)], the table the observer's aspect is tested against.
    ///
    /// @param i the entity's index in the batch
    /// @return the table's id in its world
    /// @since 0.1.0
    public int tableId(int i) {
        return tableIds[i];
    }

    /// Returns the table the entity is in, or was in before a removal: a `@Nullable` component is present when it
    /// holds it.
    ///
    /// @param i the entity's index in the batch
    /// @return the table
    /// @since 0.1.0
    public Table source(int i) {
        return sources[i];
    }

    /// Returns the table holding the values the observer reads: the entity's own for an addition or a creation, the
    /// engine's side table of captured values for a removal or a destruction.
    ///
    /// @param i the entity's index in the batch
    /// @return the table holding the values
    /// @since 0.1.0
    public Table table(int i) {
        return tables[i];
    }

    /// Returns the row of the values in [#table(int)].
    ///
    /// @param i the entity's index in the batch
    /// @return the row
    /// @since 0.1.0
    public int row(int i) {
        return rows[i];
    }

    /// Appends an entity; engine-only.
    ///
    /// @param entity the entity's handle
    /// @param source the table the aspect is tested against
    /// @param table the table holding the values
    /// @param row the row of the values in `table`
    /// @throws NullPointerException if a table is `null`
    /// @since 0.1.0
    public void add(long entity, Table source, Table table, int row) {
        requireNonNull(source, "source");
        requireNonNull(table, "table");
        if (size == entities.length) {
            var capacity = 2 * size;
            entities = Arrays.copyOf(entities, capacity);
            tableIds = Arrays.copyOf(tableIds, capacity);
            sources = Arrays.copyOf(sources, capacity);
            tables = Arrays.copyOf(tables, capacity);
            rows = Arrays.copyOf(rows, capacity);
        }
        entities[size] = entity;
        tableIds[size] = source.id();
        sources[size] = source;
        tables[size] = table;
        rows[size] = row;
        size++;
    }

    /// Empties the batch, keeping its capacity; engine-only.
    ///
    /// @since 0.1.0
    public void clear() {
        size = 0;
    }

    /// Returns the capacity of the batch's arrays.
    ///
    /// @return the number of entities the batch holds without growing
    /// @since 0.1.0
    public int capacity() {
        return entities.length;
    }
}
