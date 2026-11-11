package be.imgn.ecs.benchmarks.spike;

/** The generated cursor of {@code Velocity} for tables where it is untracked: column arrays and the current row. */
final class VelocityCursor implements VelocityView {
    private float[] dx = new float[0];
    private float[] dy = new float[0];
    private int row;

    void attach(float[] dx, float[] dy) {
        this.dx = dx;
        this.dy = dy;
    }

    void row(int row) {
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
