package be.imgn.ecs.spi;

import static java.util.Objects.checkIndex;
import static java.util.Objects.requireNonNull;

import be.imgn.ecs.Commands;
import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/// A system, generated as `$Host$$method$$System`: the loop calling the host's method for every matching entity.
///
/// The engine hands it each matching table once, through [#addTable(Table)]; [#run(float)] walks them.
///
/// A `@Parallel` system also overrides the four entry points the engine uses when it has workers:
/// [#newWorkerInstance(EngineContext)], [#openNode(float)], [#prepareChunks(GeneratedSystem)] and
/// [#run(Table, int, int, Commands)]. Every system instance starts with 128 bytes of padding, so it separates the
/// objects allocated after it (its component views, stores and queries) from those of the system allocated before.
///
/// @since 0.1.0
public abstract class GeneratedSystem extends SystemPadding {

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
    private final StartClock clock = new StartClock();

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
        clock.attach(stores);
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
        return clock.begin(info);
    }

    /// Returns the start of the system's previous run, or the first-run threshold; valid after [#begin()].
    ///
    /// @return the beginning of this run's window, excluded
    /// @since 0.1.0
    protected final int since() {
        return clock.since();
    }

    /// Raises the last start to a floor if it is older, for the world's clamp; engine-only. A system that never ran
    /// is left alone.
    ///
    /// @param floor the oldest start kept
    /// @since 0.1.0
    public final void clampStart(int floor) {
        clock.clampStart(floor);
    }

    /// Returns the number of tables matching this system; engine-only, for chunk planning.
    ///
    /// @return the number of matching tables
    /// @since 0.1.0
    public final int tableCount() {
        return tableCount;
    }

    /// Returns a table matching this system; engine-only, for chunk planning.
    ///
    /// @param index the table's index, in the order the engine handed the tables over
    /// @return the table
    /// @throws IndexOutOfBoundsException if `index` is not in `[0, tableCount())`
    /// @since 0.1.0
    public final Table table(int index) {
        checkIndex(index, tableCount);
        return tables[index];
    }

    /// Creates the instance of a `@Parallel` system a worker runs chunks with; engine-only, on the worker's own
    /// thread, when the engine is built. It shares this instance's component ids and value slots, and gets its
    /// stores, queries and inert buffer from the worker's context.
    ///
    /// @param context the worker's context
    /// @return the worker's instance
    /// @throws UnsupportedOperationException if the system is not `@Parallel`
    /// @since 0.1.0
    public GeneratedSystem newWorkerInstance(EngineContext context) {
        throw notParallel();
    }

    /// Starts a tick of a `@Parallel` system on its primary instance; engine-only. It runs the interval check,
    /// begins the run (its start and window), reads the provided values with their null checks and begins the
    /// queries, keeping all of it in fields the chunks read.
    ///
    /// @param delta the time step of the tick
    /// @return `false` if the system does not run this tick (an interval system that does not fire)
    /// @throws UnsupportedOperationException if the system is not `@Parallel`
    /// @since 0.1.0
    public boolean openNode(float delta) {
        throw notParallel();
    }

    /// Copies a tick's state from the primary instance into this worker instance and begins its queries;
    /// engine-only, after [#openNode(float)] returned `true`.
    ///
    /// @param primary the primary instance
    /// @throws UnsupportedOperationException if the system is not `@Parallel`
    /// @since 0.1.0
    public void prepareChunks(GeneratedSystem primary) {
        throw notParallel();
    }

    /// Runs one chunk of a `@Parallel` system: the method for every entity of a row range of one table, with the
    /// state [#openNode(float)] or [#prepareChunks(GeneratedSystem)] kept; engine-only.
    ///
    /// @param table a matching table
    /// @param fromRow the first row, inclusive
    /// @param toRow the last row, exclusive
    /// @param chunkCommands the chunk's buffer, passed wherever the method takes `Commands`
    /// @throws UnsupportedOperationException if the system is not `@Parallel`
    /// @since 0.1.0
    public void run(Table table, int fromRow, int toRow, Commands chunkCommands) {
        throw notParallel();
    }

    /// Runs the system once over every entity of its matching tables.
    ///
    /// @param delta the time step of the tick
    /// @since 0.1.0
    public abstract void run(float delta);

    private UnsupportedOperationException notParallel() {
        return new UnsupportedOperationException("System " + info + " is not @Parallel");
    }
}
