package be.imgn.ecs.internal;

import be.imgn.ecs.Cursor;
import be.imgn.ecs.Query;
import be.imgn.ecs.spi.Table;
import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/// The state behind a [Query]: its aspect's masks, the tables it matched, a per-table-id flag for `contains`, and
/// its pool of cursors.
///
/// A query is built at engine build for a `Query` parameter, or by `World.query` between ticks, and matched against
/// every table from then on, once per table. A parameter query is usable only while its system runs, between
/// [#begin()] and [#end()]; a world query only between ticks. The usability check reads one field on the fast path:
/// `usable`, set by `begin` and cleared by `end`, and never set on a world query, whose slow path checks the tick.
public final class QueryState implements TableListener {

    private static final ApiAccess.CursorAccess CURSORS = ApiAccess.cursors();
    private static final int INITIAL_TABLES = 8;

    private final WorldImpl world;
    private final EntityRecords records;
    private final long[] all;
    private final long[] none;
    private final long @Nullable [] any;
    private final boolean parameter;
    private final Query query;
    private final Cursor[] pool;
    private final int fullPool;

    private Table[] tables = new Table[INITIAL_TABLES];
    private int tableCount;
    // Indexed by table id, covering every table of the world, so contains needs no bounds branch.
    private boolean[] matches = new boolean[INITIAL_TABLES];
    private boolean usable;
    private int inUse;

    QueryState(WorldImpl world, AspectMasks masks, boolean parameter, int poolDepth) {
        this.world = world;
        records = world.records();
        all = masks.all();
        none = masks.none();
        any = masks.any();
        this.parameter = parameter;
        query = ApiAccess.queries().newQuery(this);
        pool = new Cursor[poolDepth];
        for (var slot = 0; slot < poolDepth; slot++) {
            pool[slot] = CURSORS.newCursor(this, slot);
        }
        fullPool = (int) ((1L << poolDepth) - 1);
    }

    /// Returns the API view.
    Query query() {
        return query;
    }

    @Override
    public void tableCreated(Table table) {
        var id = table.id();
        if (id >= matches.length) {
            matches = Arrays.copyOf(matches, Math.max(matches.length * 2, id + 1));
        }
        if (table.matches(all, none, any)) {
            matches[id] = true;
            if (tableCount == tables.length) {
                tables = Arrays.copyOf(tables, tableCount * 2);
            }
            tables[tableCount++] = table;
        }
    }

    /// Returns the matched tables; the first [#tableCount()] elements are set.
    ///
    /// @return the matched tables, in creation order
    public Table[] tables() {
        return tables;
    }

    /// Returns the number of matched tables.
    ///
    /// @return the number of matched tables
    public int tableCount() {
        return tableCount;
    }

    /// Checks that the query may be used now.
    ///
    /// @throws IllegalStateException if this is a parameter query and its system is not running, or a world query
    /// and a tick is running
    public void checkUsable() {
        if (!usable) {
            checkUnusable();
        }
    }

    private void checkUnusable() {
        if (parameter) {
            throw new IllegalStateException("A Query parameter is usable only while its system runs");
        }
        if (world.ticking()) {
            throw new IllegalStateException(
                    "A query from World.query cannot be used during a tick; take it as a system parameter");
        }
    }

    /// Returns the number of matching entities.
    ///
    /// @return the sum of the matched tables' sizes
    /// @throws IllegalStateException if the query is not usable now
    public int count() {
        checkUsable();
        var tables = this.tables;
        var count = 0;
        for (var t = 0; t < tableCount; t++) {
            count += tables[t].size();
        }
        return count;
    }

    /// Tells whether an entity matches.
    ///
    /// @param entity the entity's handle
    /// @return `true` if the entity is alive and its table matches
    /// @throws IllegalStateException if the query is not usable now
    /// @throws IllegalArgumentException if the handle is provisional
    public boolean contains(long entity) {
        checkUsable();
        if (entity < 0) {
            throw new IllegalArgumentException("Entity " + entity
                    + " is a provisional handle from Commands.create; it is real only once its buffer is applied");
        }
        return records.isAlive(entity) && matches[records.table(EntityRecords.index(entity))];
    }

    /// Hands out a cursor of the pool, open before its first row.
    ///
    /// @return the cursor
    /// @throws IllegalStateException if the query is not usable now, or if every cursor of the pool is in use
    public Cursor cursor() {
        checkUsable();
        var free = ~inUse & fullPool;
        if (free == 0) {
            throw new IllegalStateException("The query's " + pool.length
                    + " pooled cursors are all in use: close cursors left early, or raise"
                    + " EngineConfig.cursorPoolDepth for deeper nesting");
        }
        var slot = Integer.numberOfTrailingZeros(free);
        inUse |= 1 << slot;
        var cursor = pool[slot];
        CURSORS.issue(cursor);
        if (!parameter) {
            world.cursorOpened();
        }
        return cursor;
    }

    /// Creates a dedicated cursor.
    ///
    /// @return a new cursor
    /// @throws IllegalStateException if this is a parameter query, or if a tick is running
    public Cursor newCursor() {
        if (parameter) {
            throw new IllegalStateException(
                    "A Query parameter has pooled cursors only: newCursor is for queries from World.query");
        }
        checkUsable();
        return CURSORS.newCursor(this, -1);
    }

    /// Opens a dedicated cursor at its first `next()`.
    ///
    /// @throws IllegalStateException if the query is not usable now
    public void openDedicated() {
        checkUsable();
        if (!parameter) {
            world.cursorOpened();
        }
    }

    /// Takes back a cursor: frees its pool slot, if it has one, and, for a world query, ends its share of the freeze.
    ///
    /// @param slot the cursor's pool slot, or `-1` for a dedicated cursor
    public void returned(int slot) {
        if (slot >= 0) {
            inUse &= ~(1 << slot);
        }
        if (!parameter) {
            world.cursorReturned();
        }
    }

    /// Makes a parameter query usable and resets its pool, before its system's loop.
    public void begin() {
        usable = true;
        inUse = 0;
    }

    /// Resets the pool, after each call of the system's method.
    public void reset() {
        inUse = 0;
    }

    /// Makes a parameter query unusable and resets its pool, after its system's loop.
    public void end() {
        usable = false;
        inUse = 0;
    }
}
