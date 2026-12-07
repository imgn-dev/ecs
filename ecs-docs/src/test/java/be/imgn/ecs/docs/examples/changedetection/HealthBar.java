package be.imgn.ecs.docs.examples.changedetection;

import be.imgn.ecs.Component;

@Component
public interface HealthBar {
    float width();

    void width(float width);
}
