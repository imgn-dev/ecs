package be.imgn.ecs.benchmarks.spike;

/** {@code Position} as an accessor interface: the component model of the accessor shape. */
interface PositionView {
    float x();

    void x(float x);

    float y();

    void y(float y);
}
