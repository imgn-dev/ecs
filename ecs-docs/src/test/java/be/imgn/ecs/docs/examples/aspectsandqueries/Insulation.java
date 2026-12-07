package be.imgn.ecs.docs.examples.aspectsandqueries;

import be.imgn.ecs.Component;

@Component
public interface Insulation {
    float factor();

    void factor(float factor);
}
