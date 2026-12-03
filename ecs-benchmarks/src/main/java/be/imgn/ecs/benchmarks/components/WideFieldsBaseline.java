package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.spi.Table;

/// The field baselines' `WideFields`: the structure of the generated `$WideFields$$Impl`, the column arrays
/// attached per table, the row placed per row and the fields copied from the row; the systems only read it.
public final class WideFieldsBaseline extends WideFields {
    private float[] f00Column = new float[1];
    private float[] f01Column = new float[1];
    private float[] f02Column = new float[1];
    private float[] f03Column = new float[1];
    private float[] f04Column = new float[1];
    private float[] f05Column = new float[1];
    private float[] f06Column = new float[1];
    private float[] f07Column = new float[1];
    private float[] f08Column = new float[1];
    private float[] f09Column = new float[1];
    private float[] f10Column = new float[1];
    private float[] f11Column = new float[1];
    private float[] f12Column = new float[1];
    private float[] f13Column = new float[1];
    private float[] f14Column = new float[1];
    private float[] f15Column = new float[1];
    private int row;

    /// Creates a cursor with one-row columns of its own.
    public WideFieldsBaseline() {}

    /// Fetches the columns of a table.
    ///
    /// @param table the table
    /// @param first the component's first column in it
    public void attach(Table table, int first) {
        // One column after the other, in layout order: the generated `first + 9` is a magic number to Checkstyle.
        var column = first;
        f00Column = table.floats(column++);
        f01Column = table.floats(column++);
        f02Column = table.floats(column++);
        f03Column = table.floats(column++);
        f04Column = table.floats(column++);
        f05Column = table.floats(column++);
        f06Column = table.floats(column++);
        f07Column = table.floats(column++);
        f08Column = table.floats(column++);
        f09Column = table.floats(column++);
        f10Column = table.floats(column++);
        f11Column = table.floats(column++);
        f12Column = table.floats(column++);
        f13Column = table.floats(column++);
        f14Column = table.floats(column++);
        f15Column = table.floats(column++);
    }

    /// Places the cursor on a row.
    ///
    /// @param row the row
    public void row(int row) {
        this.row = row;
    }

    /// Copies the row into the fields.
    public void load() {
        f00 = f00Column[row];
        f01 = f01Column[row];
        f02 = f02Column[row];
        f03 = f03Column[row];
        f04 = f04Column[row];
        f05 = f05Column[row];
        f06 = f06Column[row];
        f07 = f07Column[row];
        f08 = f08Column[row];
        f09 = f09Column[row];
        f10 = f10Column[row];
        f11 = f11Column[row];
        f12 = f12Column[row];
        f13 = f13Column[row];
        f14 = f14Column[row];
        f15 = f15Column[row];
    }
}
