package be.imgn.ecs.spi;

import static java.util.Objects.requireNonNull;

import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/// A system, generated as `$Host$$method$$System`: the loop calling the host's method for every matching entity.
///
/// The engine hands it each matching table once, through [#addTable(Table)]; [#run(float)] walks them.
///
/// @since 0.1.0
public abstract class GeneratedSystem {

    private static final int INITIAL_TABLES = 8;

    /// The tables matching this system; the first [#tableCount] elements are set.
    ///
    /// @since 0.1.0
    protected Table[] tables = new Table[INITIAL_TABLES];

    /// The number of tables matching this system.
    ///
    /// @since 0.1.0
    protected int tableCount;

    private final SystemInfo info;
    private final @Nullable Object host;
    private @Nullable StoreSupport stores;
    private boolean started;
    private int lastStart;
    private int since;

    /// Creates a system without its host, as code generated before handles did.
    ///
    /// @param info the system's metadata
    /// @throws NullPointerException if `info` is `null`
    /// @since 0.1.0
    protected GeneratedSystem(SystemInfo info) {
        this.info = requireNonNull(info, "info");
        host = null;
    }

    /// Creates a system.
    ///
    /// @param info the system's metadata
    /// @param host the host instance the system's method is called on
    /// @throws NullPointerException if an argument is `null`
    /// @since 0.1.0
    protected GeneratedSystem(SystemInfo info, Object host) {
        this.info = requireNonNull(info, "info");
        this.host = requireNonNull(host, "host");
    }

    /// Returns the system's metadata.
    ///
    /// @return the system's metadata
    /// @since 0.1.0
    public final SystemInfo info() {
        return info;
    }

    /// Returns the host instance the system's method is called on; read once, when the engine is built.
    ///
    /// @return the host instance, or `null` for a system created without it
    /// @since 0.1.0
    public final @Nullable Object host() {
        return host;
    }

    /// Appends a matching table; engine-only.
    ///
    /// @param table a table matching the system's aspect
    /// @throws NullPointerException if `table` is `null`
    /// @since 0.1.0
    public final void addTable(Table table) {
        requireNonNull(table, "table");
        if (tableCount == tables.length) {
            tables = Arrays.copyOf(tables, tableCount * 2);
        }
        tables[tableCount++] = table;
    }

    /// Gives the system its world's counter; engine-only, at build.
    ///
    /// @param stores the world's store support, which holds the change counter
    /// @throws NullPointerException if `stores` is `null`
    /// @since 0.1.0
    public final void attach(StoreSupport stores) {
        this.stores = requireNonNull(stores, "stores");
    }

    /// Starts a run that writes components or filters by change: the previous start becomes [#since()], the counter
    /// advances, and its new value becomes the start, which the run stamps its writes with.
    ///
    /// A system that never ran gets a `since` older than any stamp the world keeps, so its first run sees every
    /// existing row as changed and added.
    ///
    /// @return the start of this run
    /// @throws IllegalStateException if the engine did not attach the system
    /// @since 0.1.0
    protected final int begin() {
        var stores = this.stores;
        if (stores == null) {
            throw new IllegalStateException("The system is not attached to a world: " + info);
        }
        var start = stores.advance();
        since = started ? lastStart : start - Integer.MAX_VALUE;
        lastStart = start;
        started = true;
        return start;
    }

    /// Returns the start of the system's previous run, or the first-run threshold; valid after [#begin()].
    ///
    /// @return the beginning of this run's window, excluded
    /// @since 0.1.0
    protected final int since() {
        return since;
    }

    /// Raises the last start to a floor if it is older, for the world's clamp; engine-only. A system that never ran
    /// is left alone.
    ///
    /// @param floor the oldest start kept
    /// @since 0.1.0
    public final void clampStart(int floor) {
        if (started && Stamps.newer(floor, lastStart)) {
            lastStart = floor;
        }
    }

    /// Runs the system once over every entity of its matching tables.
    ///
    /// @param delta the time step of the tick
    /// @since 0.1.0
    public abstract void run(float delta);
}
