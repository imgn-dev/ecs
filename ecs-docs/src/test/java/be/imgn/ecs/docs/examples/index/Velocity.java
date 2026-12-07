package be.imgn.ecs.docs.examples.index;

import be.imgn.ecs.Component;

@Component
public interface Velocity {
    float dx();

    void dx(float dx);

    float dy();

    void dy(float dy);
}
