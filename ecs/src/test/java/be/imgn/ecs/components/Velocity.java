package be.imgn.ecs.components;

import be.imgn.ecs.Component;

/// An accessor component.
@Component
public interface Velocity {
    float dx();

    void dx(float dx);

    float dy();

    void dy(float dy);
}
