package be.imgn.ecs.docs.examples.aspectsandqueries;

import be.imgn.ecs.Component;

@Component
public interface Temperature {
    float degrees();

    void degrees(float degrees);
}
