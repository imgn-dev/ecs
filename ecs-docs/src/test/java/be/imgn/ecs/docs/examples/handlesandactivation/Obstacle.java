package be.imgn.ecs.docs.examples.handlesandactivation;

import be.imgn.ecs.Component;

@Component
public interface Obstacle {
    float radius();

    void radius(float radius);
}
