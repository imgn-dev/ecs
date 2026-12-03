package be.imgn.ecs.components;

import be.imgn.ecs.Component;

/// An accessor component.
@Component
public interface Position {
    float x();

    void x(float x);

    float y();

    void y(float y);
}
