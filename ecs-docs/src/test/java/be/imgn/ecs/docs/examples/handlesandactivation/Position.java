package be.imgn.ecs.docs.examples.handlesandactivation;

import be.imgn.ecs.Component;

@Component
public interface Position {
    float x();

    void x(float x);
}
