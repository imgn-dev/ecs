package be.imgn.ecs.spi;

import static java.util.Objects.requireNonNull;

import java.util.Arrays;

/// An observer, generated as `$Host$$method$$Observer`: the loop calling the host's method for every entity of an
/// event batch that matches its aspect.
///
/// The engine tells it about every table of its world through [#match(int, boolean)], and calls
/// [#dispatch(EventBatch)] once per round in which its event happened.
///
/// @since 0.1.0
public abstract class GeneratedObserver {

    private static final boolean[] NO_TABLES = {};

    // Whether each table matches the observer's aspect, indexed by table id, covering every table of the world.
    private boolean[] matches = NO_TABLES;

    private final ObserverInfo info;
    private final Object host;
    private final StartClock clock = new StartClock();

    /// Creates an observer.
    ///
    /// @param info the observer's metadata
    /// @param host the host instance the observer's method is called on
    /// @throws NullPointerException if an argument is `null`
    /// @since 0.1.0
    protected GeneratedObserver(ObserverInfo info, Object host) {
        this.info = requireNonNull(info, "info");
        this.host = requireNonNull(host, "host");
    }

    /// Returns the observer's metadata.
    ///
    /// @return the observer's metadata
    /// @since 0.1.0
    public final ObserverInfo info() {
        return info;
    }

    /// Returns the host instance the observer's method is called on.
    ///
    /// @return the host instance
    /// @since 0.1.0
    public final Object host() {
        return host;
    }

    /// Records whether a table matches the observer's aspect; engine-only, called for every table of the world, the
    /// existing ones at engine build and each later one on its creation, before any event of it.
    ///
    /// @param tableId the table's id
    /// @param matched whether it matches
    /// @throws IllegalArgumentException if `tableId` is negative
    /// @since 0.1.0
    public final void match(int tableId, boolean matched) {
        if (tableId < 0) {
            throw new IllegalArgumentException("tableId must not be negative: " + tableId);
        }
        if (tableId >= matches.length) {
            matches = Arrays.copyOf(matches, Math.max(2 * matches.length, tableId + 1));
        }
        matches[tableId] = matched;
    }

    /// Returns whether each table matches the observer's aspect, indexed by table id, covering every table of the
    /// world. The array is replaced when a table is created, which never happens during a dispatch, so a dispatch
    /// reads it once into a local.
    ///
    /// @return the flags, by table id; the caller does not modify them
    /// @since 0.1.0
    protected final boolean[] matches() {
        return matches;
    }

    /// Gives the observer its world's counter; engine-only, at build.
    ///
    /// @param stores the world's store support, which holds the change counter
    /// @throws NullPointerException if `stores` is `null`
    /// @since 0.1.0
    public final void attach(StoreSupport stores) {
        clock.attach(stores);
    }

    /// Starts a batch that writes components or filters by change, as a system's run starts: the previous start
    /// becomes [#since()], the counter advances, and its new value becomes the start, which the batch stamps its
    /// writes with. An observer that never ran gets a `since` older than any stamp the world keeps.
    ///
    /// @return the start of this batch
    /// @throws IllegalStateException if the engine did not attach the observer
    /// @since 0.1.0
    protected final int begin() {
        return clock.begin(info);
    }

    /// Returns the start of the observer's previous batch, or the first-run threshold; valid after [#begin()].
    ///
    /// @return the beginning of this batch's window, excluded
    /// @since 0.1.0
    protected final int since() {
        return clock.since();
    }

    /// Ends a begun batch, in the `finally` that ends it: the counter advances once more, so the later rounds of the
    /// same flush or call stamp newer values than the batch's start.
    ///
    /// @throws IllegalStateException if the engine did not attach the observer
    /// @since 0.1.0
    protected final void end() {
        clock.advance(info);
    }

    /// Raises the last start to a floor if it is older, for the world's clamp; engine-only. An observer that never
    /// ran is left alone.
    ///
    /// @param floor the oldest start kept
    /// @since 0.1.0
    public final void clampStart(int floor) {
        clock.clampStart(floor);
    }

    /// Calls the host's method for every entity of a batch that matches the observer's aspect.
    ///
    /// @param batch the round's entities of the observer's event, valid during the call only
    /// @since 0.1.0
    public abstract void dispatch(EventBatch batch);
}
