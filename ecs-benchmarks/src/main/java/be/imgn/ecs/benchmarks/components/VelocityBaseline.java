package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.spi.Table;

/// The accessor baselines' `Velocity`: the structure of the generated `$Velocity$$Impl`, the column arrays attached
/// per table and the row placed per row.
public final class VelocityBaseline implements Velocity {
    private float[] dx = new float[1];
    private float[] dy = new float[1];
    private int row;

    /// Creates a cursor with one-row columns of its own.
    public VelocityBaseline() {}

    /// Fetches the columns of a table.
    ///
    /// @param table the table
    /// @param first the component's first column in it
    public void attach(Table table, int first) {
        dx = table.floats(first);
        dy = table.floats(first + 1);
    }

    /// Places the cursor on a row.
    ///
    /// @param row the row
    public void row(int row) {
        this.row = row;
    }

    @Override
    public float dx() {
        return dx[row];
    }

    @Override
    public void dx(float dx) {
        this.dx[row] = dx;
    }

    @Override
    public float dy() {
        return dy[row];
    }

    @Override
    public void dy(float dy) {
        this.dy[row] = dy;
    }
}
