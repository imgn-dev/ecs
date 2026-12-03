package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.spi.Table;

/// The field baselines' `TargetFields`: the structure of the generated `$TargetFields$$Impl`, the column arrays
/// attached per table, the row placed per row, the fields copied from the row and written back.
public final class TargetFieldsBaseline extends TargetFields {
    private long[] entityColumn = new long[1];
    private int row;

    /// Creates a cursor with one-row columns of its own.
    public TargetFieldsBaseline() {}

    /// Fetches the columns of a table.
    ///
    /// @param table the table
    /// @param first the component's first column in it
    public void attach(Table table, int first) {
        entityColumn = table.longs(first);
    }

    /// Places the cursor on a row.
    ///
    /// @param row the row
    public void row(int row) {
        this.row = row;
    }

    /// Copies the row into the fields.
    public void load() {
        entity = entityColumn[row];
    }

    /// Writes the fields back into the row.
    public void store() {
        entityColumn[row] = entity;
    }
}
