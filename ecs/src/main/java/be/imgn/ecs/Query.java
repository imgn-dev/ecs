package be.imgn.ecs;

import be.imgn.ecs.internal.ApiAccess;
import be.imgn.ecs.internal.QueryState;

/// The entities matching an aspect, kept up to date as tables are created: counted, tested, and iterated with
/// cursors. Read-only: component values are read, and written, through typed [Store]s.
///
/// A query is built once and reused. A system takes one as a parameter, annotated with its aspect:
///
/// ```java
/// @Simulation
/// void collide(@Read Position position, @ActiveEnemy @With(Health.class) Query enemies,
///              @Read Store<Position> positions) {
///     for (var cursor = enemies.cursor(); cursor.next(); ) {
///         positions.read(cursor, other);
///         ...
///     }
/// }
/// ```
///
/// Such a query is usable only while its system runs: every call throws [IllegalStateException] otherwise, also
/// through a reference the host kept. Code between ticks builds its queries with [World#query(Aspect)], at setup,
/// and may not use them during a tick.
///
/// [#cursor()] hands out a cursor from a small pool the query owns, whose depth is
/// [EngineConfig#cursorPoolDepth(int)]: nested loops over the same query take one cursor each. A cursor returns to
/// the pool when [Cursor#next()] returns `false` or when it is closed, whichever comes first; in a system, the
/// generated loop also takes every cursor back into the pool after each call of the method, so a `break` leaks
/// nothing, and a cursor is valid only within the call that obtained it. Between
/// ticks, code that leaves a loop early closes the cursor, with try-with-resources. [#newCursor()] creates a
/// dedicated cursor, kept by code between ticks.
///
/// @since 0.1.0
public final class Query {

    static {
        ApiAccess.queries(new Access());
    }

    private final QueryState state;

    private Query(QueryState state) {
        this.state = state;
    }

    /// Returns the number of matching entities.
    ///
    /// @return the sum of the sizes of the matching tables
    /// @throws IllegalStateException if this is a `Query` parameter and its system is not running, or a query from
    /// [World#query(Aspect)] and a tick is running
    /// @since 0.1.0
    public int count() {
        return state.count();
    }

    /// Tells whether an entity matches, in constant time.
    ///
    /// @param entity the entity's handle
    /// @return `true` if the entity is alive and matches; `false` for a dead or stale handle
    /// @throws IllegalArgumentException if the handle is provisional
    /// @throws IllegalStateException if this is a `Query` parameter and its system is not running, or a query from
    /// [World#query(Aspect)] and a tick is running
    /// @since 0.1.0
    public boolean contains(long entity) {
        return state.contains(entity);
    }

    /// Hands out a cursor of the query's pool, before its first row.
    ///
    /// Between ticks, the cursor freezes the world's structure from now until it returns: see [Cursor].
    ///
    /// @return a pooled cursor
    /// @throws IllegalStateException if every pooled cursor is in use, if this is a `Query` parameter and its
    /// system is not running, or a query from [World#query(Aspect)] and a tick is running
    /// @since 0.1.0
    public Cursor cursor() {
        return state.cursor();
    }

    /// Creates a dedicated cursor, for code between ticks that keeps it; it allocates, so create it at setup.
    ///
    /// A dedicated cursor freezes the world's structure from its first [Cursor#next()] until `next()` returns
    /// `false` or it is closed; its next `next()` after that starts over.
    ///
    /// @return a new cursor
    /// @throws IllegalStateException if this is a `Query` parameter, which has pooled cursors only, or if a tick is
    /// running
    /// @since 0.1.0
    public Cursor newCursor() {
        return state.newCursor();
    }

    // The engine's bridge to the constructor and the state, which are not part of the API.
    private static final class Access implements ApiAccess.QueryAccess {
        @Override
        public Query newQuery(QueryState state) {
            return new Query(state);
        }

        @Override
        public QueryState state(Query query) {
            return query.state;
        }
    }
}
