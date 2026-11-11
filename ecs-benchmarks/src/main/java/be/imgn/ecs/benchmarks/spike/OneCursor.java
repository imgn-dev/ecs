package be.imgn.ecs.benchmarks.spike;

/** The generated cursor of {@code One} for tables where it is untracked: column arrays and the current row. */
final class OneCursor implements OneView {
    private float[] value = new float[0];
    private int row;

    void attach(float[] value) {
        this.value = value;
    }

    void row(int row) {
        this.row = row;
    }

    @Override
    public float value() {
        return value[row];
    }

    @Override
    public void value(float value) {
        this.value[row] = value;
    }
}
