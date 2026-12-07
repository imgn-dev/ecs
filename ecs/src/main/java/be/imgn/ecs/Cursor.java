package be.imgn.ecs;

import be.imgn.ecs.internal.ApiAccess;
import be.imgn.ecs.internal.QueryState;
import be.imgn.ecs.spi.Columns;
import be.imgn.ecs.spi.Table;
import org.jspecify.annotations.Nullable;

/// A position in the entities of a [Query], moved forward by [#next()]; component values at that position are read
/// with [Store#read(Cursor, Object)].
///
/// ```java
/// try (var cursor = frozen.cursor()) {
///     while (cursor.next()) {
///         temperatures.read(cursor, temperature);
///         ...
///     }
/// }
/// ```
///
/// A pooled cursor, from [Query#cursor()], returns to its query's pool when `next()` returns `false` or when it is
/// closed, whichever comes first; closing it again does nothing. A returned cursor is invalid until the pool hands it
/// out again: `next()` returns `false`, [#entity()] throws, and [#close()] does nothing. Keeping a pooled cursor
/// after it returned, and using it once the pool handed it to other code, is unsupported. A dedicated cursor, from
/// [Query#newCursor()], starts over at its next `next()` after it returned.
///
/// **Cursors of a `Query` parameter.** Such a cursor is valid only within the call of the system method that
/// obtained it. After each call, the generated loop takes every cursor of the query back into its pool with one
/// store, without touching the cursors: one kept past the call is unsupported, and is not checked on every `next()`.
/// The query's usability is checked when a cursor opens and when it enters a table, so such a cursor throws
/// [IllegalStateException] at the latest when it reaches its next table outside its system's run.
///
/// **Frozen structure.** Between ticks, a cursor is open from [Query#cursor()] (pooled) or its first `next()`
/// (dedicated) until it returns. While any cursor is open, the world's structural calls throw
/// [IllegalStateException]: the world's `create`, `destroy`, `add`s, `remove` and `trim`, and the immediate `add`s
/// and `remove` of every store. Changes are recorded in [World#commands()] instead, and applied when the last open
/// cursor returns. Inside a system the tick already freezes the structure, so cursors there freeze nothing more.
///
/// @since 0.1.0
public final class Cursor implements AutoCloseable {

    private static final long[] NO_ENTITIES = {};

    static {
        ApiAccess.cursors(new Access());
    }

    private final QueryState query;
    private final int slot;
    // A query with change filters skips rows and tables; the others keep the unfiltered path.
    private final boolean filtered;
    // A filtered cursor's stamp columns of its table, filled once per table, one slot per listed component.
    private final int[][][] stamps;
    private boolean open;
    private int index;
    private @Nullable Table table;
    private @Nullable Columns columns;
    private long[] entities = NO_ENTITIES;
    // A cursor off any row has row -1 and size 0, so one unsigned compare of row against size tells it is on a row.
    private int row = -1;
    private int size;
    // The fast path's bound: the table's size for an unfiltered cursor, always 0 for a filtered one, whose every
    // next() takes the slow path that tests the change filters; so next() tests no flag per call.
    private int limit;

    private Cursor(QueryState query, int slot) {
        this.query = query;
        this.slot = slot;
        filtered = query.filtered();
        stamps = query.newStampColumns();
    }

    /// Moves to the next matching entity.
    ///
    /// @return `true` if the cursor is on an entity; `false` once every entity was visited, which returns the
    /// cursor, or if the cursor was already returned to its pool
    /// @throws IllegalStateException if the cursor opens or enters a table while its query is not usable (a `Query`
    /// parameter whose system is not running, or a dedicated cursor of a query from [World#query(Aspect)] during a
    /// tick), or if applying [World#commands()] when the last open cursor returns throws it
    /// @since 0.1.0
    public boolean next() {
        if (++row < limit) {
            return true;
        }
        return filtered ? nextFiltered() : advance();
    }

    // From the row next() stepped to, skips the rows that do not pass the change filters; advance skips the tables
    // that cannot, and puts the cursor on a table's first row, which the loop tests next.
    private boolean nextFiltered() {
        while (true) {
            for (; row < size; row++) {
                if (query.passes(stamps, row)) {
                    return true;
                }
            }
            if (!advance()) {
                return false;
            }
        }
    }

    /// Returns the entity the cursor is on.
    ///
    /// @return the entity's handle
    /// @throws IllegalStateException if the cursor is not on an entity: before the first `next()`, after `next()`
    /// returned `false`, or once returned
    /// @since 0.1.0
    public long entity() {
        checkPositioned();
        return entities[row];
    }

    /// Returns the cursor to its pool, or ends a dedicated cursor's pass; does nothing on a cursor already returned.
    ///
    /// @throws IllegalStateException if applying [World#commands()] when the last open cursor returns throws it
    /// @since 0.1.0
    @Override
    public void close() {
        if (open) {
            release();
        }
    }

    // Enters the next non-empty table, or returns the cursor at the end: the slow path of next().
    private boolean advance() {
        if (!open) {
            if (slot >= 0) {
                row = -1;
                return false;
            }
            query.openDedicated();
            open = true;
            index = -1;
        } else {
            query.checkUsable();
        }
        var tables = query.tables();
        var count = query.tableCount();
        while (++index < count) {
            var next = tables[index];
            var n = next.size();
            if (n != 0 && !query.skips(next)) {
                table = next;
                columns = next.columns();
                entities = next.entities();
                size = n;
                row = 0;
                if (filtered) {
                    query.stampColumns(next, stamps);
                } else {
                    limit = n;
                }
                return true;
            }
        }
        release();
        return false;
    }

    private void issue() {
        open = true;
        index = -1;
        clearPosition();
    }

    // The state is cleared before the query takes the cursor back, which may apply the world's commands and throw.
    private void release() {
        open = false;
        clearPosition();
        query.returned(slot);
    }

    private void clearPosition() {
        table = null;
        columns = null;
        entities = NO_ENTITIES;
        row = -1;
        size = 0;
        limit = 0;
    }

    private void checkPositioned() {
        if (Integer.compareUnsigned(row, size) >= 0) {
            throw new IllegalStateException(
                    "The cursor is not on an entity: call next() first, and only while it returns true");
        }
    }

    private Table positionedTable() {
        checkPositioned();
        return requirePositioned(table);
    }

    private Columns positionedColumns() {
        checkPositioned();
        return requirePositioned(columns);
    }

    // A positioned cursor always has its table and holder.
    private static <T> T requirePositioned(@Nullable T value) {
        if (value == null) {
            throw new IllegalStateException("The cursor is not on an entity");
        }
        return value;
    }

    // The engine's and the generated code's bridge to the constructor and the position, which are not part of the
    // API.
    private static final class Access implements ApiAccess.CursorAccess {
        @Override
        public Cursor newCursor(QueryState query, int slot) {
            return new Cursor(query, slot);
        }

        @Override
        public void issue(Cursor cursor) {
            cursor.issue();
        }

        @Override
        public Table table(Cursor cursor) {
            return cursor.positionedTable();
        }

        @Override
        public Columns columns(Cursor cursor) {
            return cursor.positionedColumns();
        }

        @Override
        public int row(Cursor cursor) {
            return cursor.row;
        }
    }
}
