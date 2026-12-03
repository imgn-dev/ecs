package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.spi.Table;

/// The accessor baselines' `One`: the structure of the generated `$One$$Impl`, the column array attached per table
/// and the row placed per row.
public final class OneBaseline implements One {
    private float[] value = new float[1];
    private int row;

    /// Creates a cursor with a one-row column of its own.
    public OneBaseline() {}

    /// Fetches the column of a table.
    ///
    /// @param table the table
    /// @param first the component's column in it
    public void attach(Table table, int first) {
        value = table.floats(first);
    }

    /// Places the cursor on a row.
    ///
    /// @param row the row
    public void row(int row) {
        this.row = row;
    }

    @Override
    public float value() {
        return value[row];
    }

    @Override
    public void value(float value) {
        this.value[row] = value;
    }
}
