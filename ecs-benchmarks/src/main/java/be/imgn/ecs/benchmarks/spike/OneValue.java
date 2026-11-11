package be.imgn.ecs.benchmarks.spike;

/** A value holder implementing {@code OneView}, as an accessor engine would have for values outside tables. */
final class OneValue implements OneView {
    private float value;

    @Override
    public float value() {
        return value;
    }

    @Override
    public void value(float value) {
        this.value = value;
    }
}
