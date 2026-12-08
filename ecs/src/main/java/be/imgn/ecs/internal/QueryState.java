package be.imgn.ecs.internal;

import static java.util.Objects.requireNonNull;

import be.imgn.ecs.Cursor;
import be.imgn.ecs.Query;
import be.imgn.ecs.spi.Stamps;
import be.imgn.ecs.spi.Table;
import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/// The state behind a [Query]: its aspect's masks, the tables it matched, a per-table-id flag for `contains`, its
/// pool of cursors, and its change filters with their window.
///
/// A query is built at engine build for a `Query` parameter, or by `World.query` between ticks, and matched against
/// every table from then on, once per table. A parameter query is usable only while its system runs, between
/// [#begin()] and [#end()]; a world query only between ticks. The usability check reads one field on the fast path:
/// `usable`, set by `begin` and cleared by `end`, and never set on a world query, whose slow path checks the tick.
///
/// A query with change filters holds the entities that passed each of its groups (a change, or an addition, of one
/// of the group's components) in its window, `since < stamp < until`. A parameter query takes its system's window
/// from [#begin(int, int)]. A world query keeps its last start: opening a cursor while none of its cursors is open
/// starts a pass, whose window runs from the last start to a fresh counter value, which becomes the last start;
/// outside a pass, `count` and `contains` answer what a pass started now would see.
public abstract sealed class QueryState extends LeftPadding implements TableListener permits PaddedQueryState {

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
    // Change filters: the component ids of each group; a row passes a group when one of them is in the window.
    private final int[][] changedGroups;
    private final int[][] addedGroups;
    private final boolean filtered;
    private int since;
    private int until;
    // A world query's: the end of its last pass's window, and its open cursors, pooled and dedicated.
    private int lastStart;
    private int openCount;
    // The stamp columns count() tests a table with; filled per table.
    private final int[][][] countStamps;

    QueryState(
            WorldImpl world,
            AspectMasks masks,
            boolean parameter,
            int poolDepth,
            int[][] changedGroups,
            int[][] addedGroups) {
        this.changedGroups = changedGroups;
        this.addedGroups = addedGroups;
        filtered = changedGroups.length != 0 || addedGroups.length != 0;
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
        countStamps = newStampColumns();
    }

    /// Creates a query without change filters.
    static QueryState create(WorldImpl world, AspectMasks masks, boolean parameter, int poolDepth) {
        return new PaddedQueryState(world, masks, parameter, poolDepth, new int[0][], new int[0][]);
    }

    /// Creates a query with change filters: the component ids of each `changed` and `added` group.
    static QueryState create(
            WorldImpl world,
            AspectMasks masks,
            boolean parameter,
            int poolDepth,
            int[][] changedGroups,
            int[][] addedGroups) {
        return new PaddedQueryState(world, masks, parameter, poolDepth, changedGroups, addedGroups);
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
        if (!filtered) {
            for (var t = 0; t < tableCount; t++) {
                count += tables[t].size();
            }
            return count;
        }
        refreshWindow();
        for (var t = 0; t < tableCount; t++) {
            var table = tables[t];
            if (!skips(table)) {
                stampColumns(table, countStamps);
                for (var row = 0; row < table.size(); row++) {
                    if (passes(countStamps, row)) {
                        count++;
                    }
                }
            }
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
        if (!records.isAlive(entity)) {
            return false;
        }
        var index = EntityRecords.index(entity);
        var tableId = records.table(index);
        if (!matches[tableId]) {
            return false;
        }
        if (!filtered) {
            return true;
        }
        refreshWindow();
        return passes(world.tables().get(tableId), records.row(index));
    }

    /// Tells whether the query has change filters.
    ///
    /// @return `true` if it has a `changed` or an `added` group
    public boolean filtered() {
        return filtered;
    }

    /// Tells whether a table holds no row the window can pass: for some group, none of its components' latest
    /// stamps is newer than the window's start. Always `false` for a query without change filters.
    ///
    /// @param table a matched table
    /// @return `true` if the table can be skipped
    public boolean skips(Table table) {
        return filtered && (stale(table, changedGroups) || stale(table, addedGroups));
    }

    private boolean stale(Table table, int[][] groups) {
        for (var group : groups) {
            var fresh = false;
            for (var component : group) {
                if (Stamps.newer(table.latestStamp(component), since)) {
                    fresh = true;
                    break;
                }
            }
            if (!fresh) {
                return true;
            }
        }
        return false;
    }

    /// Allocates a holder of stamp columns for a scan of the matched tables: one slot per listed component of each
    /// group, changed groups first, then added groups. [#stampColumns(Table, int\[\]\[\]\[\])] fills it once
    /// per table, so the rows are tested without reading the table's holder again. Empty for a query without change
    /// filters.
    ///
    /// @return the holder
    public int[][][] newStampColumns() {
        var holder = new int[changedGroups.length + addedGroups.length][][];
        for (var g = 0; g < changedGroups.length; g++) {
            holder[g] = new int[changedGroups[g].length][];
        }
        for (var g = 0; g < addedGroups.length; g++) {
            holder[changedGroups.length + g] = new int[addedGroups[g].length][];
        }
        return holder;
    }

    /// Fills a holder from [#newStampColumns()] with a matched table's stamp columns. Every listed component is
    /// required and tracked in every table holding it, so a matched table has all of them.
    ///
    /// @param table a matched table
    /// @param into the holder
    public void stampColumns(Table table, int[][][] into) {
        for (var g = 0; g < changedGroups.length; g++) {
            var group = changedGroups[g];
            for (var i = 0; i < group.length; i++) {
                into[g][i] = requireNonNull(table.changedStamps(group[i]), "untracked change filter");
            }
        }
        for (var g = 0; g < addedGroups.length; g++) {
            var group = addedGroups[g];
            for (var i = 0; i < group.length; i++) {
                into[changedGroups.length + g][i] = requireNonNull(table.addedStamps(group[i]), "untracked filter");
            }
        }
    }

    /// Tells whether a row passes the change filters in the current window, from a holder filled for its table.
    ///
    /// @param stamps the holder, filled with the row's table
    /// @param row a row of that table
    /// @return `true` if the row passes every group
    public boolean passes(int[][][] stamps, int row) {
        var since = this.since;
        var until = this.until;
        for (var group : stamps) {
            var fresh = false;
            for (var column : group) {
                if (Stamps.within(column[row], since, until)) {
                    fresh = true;
                    break;
                }
            }
            if (!fresh) {
                return false;
            }
        }
        return true;
    }

    // Whether one row passes the change filters, reading the table's columns: for contains.
    private boolean passes(Table table, int row) {
        for (var group : changedGroups) {
            if (!within(group, table, row, true)) {
                return false;
            }
        }
        for (var group : addedGroups) {
            if (!within(group, table, row, false)) {
                return false;
            }
        }
        return true;
    }

    private boolean within(int[] group, Table table, int row, boolean changed) {
        for (var component : group) {
            var stamps = changed ? table.changedStamps(component) : table.addedStamps(component);
            if (stamps != null && Stamps.within(stamps[row], since, until)) {
                return true;
            }
        }
        return false;
    }

    // Outside a pass, a world query's window is the one a pass started now would have.
    private void refreshWindow() {
        if (!parameter && openCount == 0) {
            since = lastStart;
            until = world.counter() + 1;
        }
    }

    /// Sets a world query's last start, when it is built: the counter's value then.
    void built(int counter) {
        lastStart = counter;
    }

    /// Returns a world query's last start, for tests of the clamp.
    int lastStart() {
        return lastStart;
    }

    /// Raises a world query's last start to a floor if it is older, for the world's clamp.
    void clampStart(int floor) {
        if (Stamps.newer(floor, lastStart)) {
            lastStart = floor;
        }
    }

    // A world query's cursor opens: the first of its open cursors starts a pass, and every one freezes the world.
    private void opened() {
        if (parameter) {
            return;
        }
        if (openCount++ == 0 && filtered) {
            world.clampIfDue();
            var pass = world.advance();
            // Writes made during the pass stamp values after its end, for the next pass.
            world.advance();
            since = lastStart;
            until = pass;
            lastStart = pass;
        }
        world.cursorOpened();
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
        opened();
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
        opened();
    }

    /// Takes back a cursor: frees its pool slot, if it has one, and, for a world query, ends its share of the freeze.
    ///
    /// @param slot the cursor's pool slot, or `-1` for a dedicated cursor
    public void returned(int slot) {
        if (slot >= 0) {
            inUse &= ~(1 << slot);
        }
        if (!parameter) {
            openCount--;
            world.cursorReturned();
        }
    }

    /// Makes a parameter query usable and resets its pool, before its system's loop.
    public void begin() {
        usable = true;
        inUse = 0;
    }

    /// Makes a parameter query with change filters usable for a run with its system's window, and resets its pool.
    public void begin(int since, int start) {
        this.since = since;
        until = start;
        begin();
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
