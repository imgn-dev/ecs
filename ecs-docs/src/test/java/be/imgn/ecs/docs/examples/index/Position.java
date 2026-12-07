package be.imgn.ecs.docs.examples.index;

import be.imgn.ecs.Component;

@Component
public interface Position {
    float x();

    void x(float x);

    float y();

    void y(float y);
}
