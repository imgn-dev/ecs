package be.imgn.ecs.benchmarks.spike;

/** A value holder implementing {@code PositionView}, as an accessor engine would have for values outside tables. */
final class PositionValue implements PositionView {
    private float x;
    private float y;

    @Override
    public float x() {
        return x;
    }

    @Override
    public void x(float x) {
        this.x = x;
    }

    @Override
    public float y() {
        return y;
    }

    @Override
    public void y(float y) {
        this.y = y;
    }
}
