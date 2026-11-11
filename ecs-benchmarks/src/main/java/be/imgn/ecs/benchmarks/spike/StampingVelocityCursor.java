package be.imgn.ecs.benchmarks.spike;

/**
 * The generated cursor of {@code Velocity} for tables where it is tracked: a setter stamps the row when the bits
 * change.
 */
final class StampingVelocityCursor implements VelocityView {
    private float[] dx = new float[0];
    private float[] dy = new float[0];
    private int[] changed = new int[0];
    private int stamp;
    private boolean touched;
    private int row;

    void attach(float[] dx, float[] dy, int[] changed, int stamp) {
        this.dx = dx;
        this.dy = dy;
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
    public float dx() {
        return dx[row];
    }

    @Override
    public void dx(float dx) {
        if (Float.floatToRawIntBits(dx) != Float.floatToRawIntBits(this.dx[row])) {
            this.dx[row] = dx;
            changed[row] = stamp;
            touched = true;
        }
    }

    @Override
    public float dy() {
        return dy[row];
    }

    @Override
    public void dy(float dy) {
        if (Float.floatToRawIntBits(dy) != Float.floatToRawIntBits(this.dy[row])) {
            this.dy[row] = dy;
            changed[row] = stamp;
            touched = true;
        }
    }
}
