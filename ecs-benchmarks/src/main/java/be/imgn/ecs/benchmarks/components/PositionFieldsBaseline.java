package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.spi.Table;

/// The field baselines' `PositionFields`: the structure of the generated `$PositionFields$$Impl`, the column arrays
/// attached per table, the row placed per row, the fields copied from the row and written back.
public final class PositionFieldsBaseline extends PositionFields {
    private float[] xColumn = new float[1];
    private float[] yColumn = new float[1];
    private int row;

    /// Creates a cursor with one-row columns of its own.
    public PositionFieldsBaseline() {}

    /// Fetches the columns of a table.
    ///
    /// @param table the table
    /// @param first the component's first column in it
    public void attach(Table table, int first) {
        xColumn = table.floats(first);
        yColumn = table.floats(first + 1);
    }

    /// Places the cursor on a row.
    ///
    /// @param row the row
    public void row(int row) {
        this.row = row;
    }

    /// Copies the row into the fields.
    public void load() {
        x = xColumn[row];
        y = yColumn[row];
    }

    /// Writes the fields back into the row.
    public void store() {
        xColumn[row] = x;
        yColumn[row] = y;
    }
}
