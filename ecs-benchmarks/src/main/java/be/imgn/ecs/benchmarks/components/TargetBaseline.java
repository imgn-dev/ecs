package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.spi.Table;

/// The accessor baselines' `Target`: the structure of the generated `$Target$$Impl`, the column array attached per
/// table and the row placed per row.
public final class TargetBaseline implements Target {
    private long[] entity = new long[1];
    private int row;

    /// Creates a cursor with a one-row column of its own.
    public TargetBaseline() {}

    /// Fetches the column of a table.
    ///
    /// @param table the table
    /// @param first the component's column in it
    public void attach(Table table, int first) {
        entity = table.longs(first);
    }

    /// Places the cursor on a row.
    ///
    /// @param row the row
    public void row(int row) {
        this.row = row;
    }

    @Override
    public long entity() {
        return entity[row];
    }

    @Override
    public void entity(long entity) {
        this.entity[row] = entity;
    }
}
