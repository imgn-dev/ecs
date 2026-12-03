package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.spi.Table;

/// The field baselines' `OneFields`: the structure of the generated `$OneFields$$Impl`, the column arrays
/// attached per table, the row placed per row, the fields copied from the row and written back.
public final class OneFieldsBaseline extends OneFields {
    private float[] valueColumn = new float[1];
    private int row;

    /// Creates a cursor with one-row columns of its own.
    public OneFieldsBaseline() {}

    /// Fetches the columns of a table.
    ///
    /// @param table the table
    /// @param first the component's first column in it
    public void attach(Table table, int first) {
        valueColumn = table.floats(first);
    }

    /// Places the cursor on a row.
    ///
    /// @param row the row
    public void row(int row) {
        this.row = row;
    }

    /// Copies the row into the fields.
    public void load() {
        value = valueColumn[row];
    }

    /// Writes the fields back into the row.
    public void store() {
        valueColumn[row] = value;
    }
}
