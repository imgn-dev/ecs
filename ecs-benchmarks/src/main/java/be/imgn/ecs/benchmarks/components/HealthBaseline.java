package be.imgn.ecs.benchmarks.components;

/// The field baselines' `Health`: the structure of the generated `$Health$$Impl`, the column array attached per
/// table, the row placed per row, the field copied from the row and written back.
public final class HealthBaseline extends Health {
    private int[] pointsColumn = new int[1];
    private int row;

    /// Creates a cursor with a one-row column of its own.
    public HealthBaseline() {}

    /// Fetches the column of a table.
    ///
    /// @param points the table's column of the component
    public void attach(int[] points) {
        pointsColumn = points;
    }

    /// Places the cursor on a row.
    ///
    /// @param row the row
    public void row(int row) {
        this.row = row;
    }

    /// Copies the row into the field.
    public void load() {
        points = pointsColumn[row];
    }

    /// Writes the field back into the row.
    public void store() {
        pointsColumn[row] = points;
    }
}
