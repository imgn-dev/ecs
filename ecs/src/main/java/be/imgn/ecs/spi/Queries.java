package be.imgn.ecs.spi;

import be.imgn.ecs.Query;
import be.imgn.ecs.internal.ApiAccess;

/// The run of a system's `Query` parameters, bracketed by the generated loop; engine-only.
///
/// The loop calls [#begin(Query)] once before it, [#reset(Query)] after each call of the system's method, and
/// [#end(Query)] once after it, in a `finally`, so the query is usable only during its system's run, and a cursor
/// the method left open returns to its pool.
///
/// @since 0.1.0
public final class Queries {

    private static final ApiAccess.QueryAccess ACCESS = ApiAccess.queries();

    private Queries() {}

    /// Makes a `Query` parameter usable and resets its cursor pool, before its system's loop.
    ///
    /// @param query the query
    /// @throws NullPointerException if `query` is `null`
    /// @since 0.1.0
    public static void begin(Query query) {
        ACCESS.state(query).begin();
    }

    /// Makes a `Query` parameter with change filters usable for a run and resets its cursor pool, before its
    /// system's loop: its entities are those whose filtered components changed, or were added, in the window
    /// `since < stamp < start`, for the whole run.
    ///
    /// @param query the query
    /// @param since the start of the window, excluded: the system's previous start
    /// @param start the end of the window, excluded: the system's current start
    /// @throws NullPointerException if `query` is `null`
    /// @since 0.1.0
    public static void begin(Query query, int since, int start) {
        ACCESS.state(query).begin(since, start);
    }

    /// Resets a `Query` parameter's cursor pool, after each call of its system's method.
    ///
    /// @param query the query
    /// @throws NullPointerException if `query` is `null`
    /// @since 0.1.0
    public static void reset(Query query) {
        ACCESS.state(query).reset();
    }

    /// Makes a `Query` parameter unusable and resets its cursor pool, after its system's loop.
    ///
    /// @param query the query
    /// @throws NullPointerException if `query` is `null`
    /// @since 0.1.0
    public static void end(Query query) {
        ACCESS.state(query).end();
    }
}
