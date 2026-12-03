package be.imgn.ecs.spi;

import static java.util.Objects.requireNonNull;

import java.util.Arrays;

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

    /// Creates a system.
    ///
    /// @param info the system's metadata
    /// @throws NullPointerException if `info` is `null`
    /// @since 0.1.0
    protected GeneratedSystem(SystemInfo info) {
        this.info = requireNonNull(info, "info");
    }

    /// Returns the system's metadata.
    ///
    /// @return the system's metadata
    /// @since 0.1.0
    public final SystemInfo info() {
        return info;
    }

    /// Appends a matching table; engine-only.
    ///
    /// @param table a table holding every component of the system
    /// @throws NullPointerException if `table` is `null`
    /// @since 0.1.0
    public final void addTable(Table table) {
        requireNonNull(table, "table");
        if (tableCount == tables.length) {
            tables = Arrays.copyOf(tables, tableCount * 2);
        }
        tables[tableCount++] = table;
    }

    /// Runs the system once over every entity of its matching tables.
    ///
    /// @param delta the time step of the tick
    /// @since 0.1.0
    public abstract void run(float delta);
}
