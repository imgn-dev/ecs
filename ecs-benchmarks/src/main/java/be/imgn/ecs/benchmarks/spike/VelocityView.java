package be.imgn.ecs.benchmarks.spike;

/** {@code Velocity} as an accessor interface: the component model of the accessor shape. */
interface VelocityView {
    float dx();

    void dx(float dx);

    float dy();

    void dy(float dy);
}
