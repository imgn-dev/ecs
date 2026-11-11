package be.imgn.ecs.benchmarks.spike;

/**
 * The generated cursor of {@code Position} for tables where it is tracked: a setter stamps the row when the bits
 * change.
 */
final class StampingPositionCursor implements PositionView {
    private float[] x = new float[0];
    private float[] y = new float[0];
    private int[] changed = new int[0];
    private int stamp;
    private boolean touched;
    private int row;

    void attach(float[] x, float[] y, int[] changed, int stamp) {
        this.x = x;
        this.y = y;
        this.changed = changed;
        this.stamp = stamp;
        this.touched = false;
    }

    void row(int row) {
        this.row = row;
    }

    /** Whether a row was stamped since {@link #attach}. */
    boolean touched() {
        return touched;
    }

    @Override
    public float x() {
        return x[row];
    }

    @Override
    public void x(float x) {
        if (Float.floatToRawIntBits(x) != Float.floatToRawIntBits(this.x[row])) {
            this.x[row] = x;
            changed[row] = stamp;
            touched = true;
        }
    }

    @Override
    public float y() {
        return y[row];
    }

    @Override
    public void y(float y) {
        if (Float.floatToRawIntBits(y) != Float.floatToRawIntBits(this.y[row])) {
            this.y[row] = y;
            changed[row] = stamp;
            touched = true;
        }
    }
}
