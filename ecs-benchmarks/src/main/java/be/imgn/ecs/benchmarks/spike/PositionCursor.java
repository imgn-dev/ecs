package be.imgn.ecs.benchmarks.spike;

/** The generated cursor of {@code Position} for tables where it is untracked: column arrays and the current row. */
final class PositionCursor implements PositionView {
    private float[] x = new float[0];
    private float[] y = new float[0];
    private int row;

    void attach(float[] x, float[] y) {
        this.x = x;
        this.y = y;
    }

    void row(int row) {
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
