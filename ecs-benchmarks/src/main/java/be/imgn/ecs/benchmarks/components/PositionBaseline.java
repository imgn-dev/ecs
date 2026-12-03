package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.spi.Table;

/// The accessor baselines' `Position`: the structure of the generated `$Position$$Impl`, the column arrays attached
/// per table and the row placed per row.
public final class PositionBaseline implements Position {
    private float[] x = new float[1];
    private float[] y = new float[1];
    private int row;

    /// Creates a cursor with one-row columns of its own.
    public PositionBaseline() {}

    /// Fetches the columns of a table.
    ///
    /// @param table the table
    /// @param first the component's first column in it
    public void attach(Table table, int first) {
        x = table.floats(first);
        y = table.floats(first + 1);
    }

    /// Fetches the columns of a table that is not an engine table: `CommandsBenchmark`'s hand-written storage.
    ///
    /// @param x the table's column of the abscissa
    /// @param y the table's column of the ordinate
    public void attach(float[] x, float[] y) {
        this.x = x;
        this.y = y;
    }

    /// Places the cursor on a row.
    ///
    /// @param row the row
    public void row(int row) {
        this.row = row;
    }

    @Override
    public float x() {
        return x[row];
    }

    @Override
    public void x(float x) {
        this.x[row] = x;
    }

    @Override
    public float y() {
        return y[row];
    }

    @Override
    public void y(float y) {
        this.y[row] = y;
    }
}
