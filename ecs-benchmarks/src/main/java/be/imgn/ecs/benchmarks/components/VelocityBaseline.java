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

    /// Fetches the columns of a table that is not an engine table: `CommandsBenchmark`'s hand-written storage.
    ///
    /// @param dx the table's column of the abscissa per second
    /// @param dy the table's column of the ordinate per second
    public void attach(float[] dx, float[] dy) {
        this.dx = dx;
        this.dy = dy;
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
