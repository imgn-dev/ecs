package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.spi.Table;

/// The field baselines' `VelocityFields`: the structure of the generated `$VelocityFields$$Impl`, the column arrays
/// attached per table, the row placed per row, and the fields copied from the row and back into it.
public final class VelocityFieldsBaseline extends VelocityFields {
    private float[] dxColumn = new float[1];
    private float[] dyColumn = new float[1];
    private int row;

    /// Creates a cursor with one-row columns of its own.
    public VelocityFieldsBaseline() {}

    /// Fetches the columns of a table.
    ///
    /// @param table the table
    /// @param first the component's first column in it
    public void attach(Table table, int first) {
        dxColumn = table.floats(first);
        dyColumn = table.floats(first + 1);
    }

    /// Fetches the columns of a table that is not an engine table: arrays of a baseline's own.
    ///
    /// @param dx the column of `dx`
    /// @param dy the column of `dy`
    public void attach(float[] dx, float[] dy) {
        dxColumn = dx;
        dyColumn = dy;
    }

    /// Places the cursor on a row.
    ///
    /// @param row the row
    public void row(int row) {
        this.row = row;
    }

    /// Copies the row into the fields.
    public void load() {
        dx = dxColumn[row];
        dy = dyColumn[row];
    }

    /// Writes the fields back into the row.
    public void store() {
        dxColumn[row] = dx;
        dyColumn[row] = dy;
    }
}
