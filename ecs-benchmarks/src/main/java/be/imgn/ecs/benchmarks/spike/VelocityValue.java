package be.imgn.ecs.benchmarks.spike;

/** A value holder implementing {@code VelocityView}, as an accessor engine would have for values outside tables. */
final class VelocityValue implements VelocityView {
    private float dx;
    private float dy;

    @Override
    public float dx() {
        return dx;
    }

    @Override
    public void dx(float dx) {
        this.dx = dx;
    }

    @Override
    public float dy() {
        return dy;
    }

    @Override
    public void dy(float dy) {
        this.dy = dy;
    }
}
