package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.spi.Table;

/// The accessor baselines' `HealthPoints`: the structure of the generated `$HealthPoints$$Impl`, the column array
/// attached per table and the row placed per row.
public final class HealthPointsBaseline implements HealthPoints {
    private int[] points = new int[1];
    private int row;

    /// Creates a cursor with a one-row column of its own.
    public HealthPointsBaseline() {}

    /// Fetches the column of a table.
    ///
    /// @param table the table
    /// @param first the component's first column in it
    public void attach(Table table, int first) {
        points = table.ints(first);
    }

    /// Places the cursor on a row.
    ///
    /// @param row the row
    public void row(int row) {
        this.row = row;
    }

    @Override
    public int points() {
        return points[row];
    }

    @Override
    public void points(int points) {
        this.points[row] = points;
    }
}
