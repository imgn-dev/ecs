package be.imgn.ecs.docs.examples.providedvalues;

import be.imgn.ecs.Component;

@Component
public interface Position {
    float x();

    void x(float x);
}
