package be.imgn.ecs.benchmarks.spike;

/** The generated cursor of {@code One} for tables where it is tracked: a setter stamps the row when the bits change. */
final class StampingOneCursor implements OneView {
    private float[] value = new float[0];
    private int[] changed = new int[0];
    private int stamp;
    private boolean touched;
    private int row;

    void attach(float[] value, int[] changed, int stamp) {
        this.value = value;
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
    public float value() {
        return value[row];
    }

    @Override
    public void value(float value) {
        if (Float.floatToRawIntBits(value) != Float.floatToRawIntBits(this.value[row])) {
            this.value[row] = value;
            changed[row] = stamp;
            touched = true;
        }
    }
}
