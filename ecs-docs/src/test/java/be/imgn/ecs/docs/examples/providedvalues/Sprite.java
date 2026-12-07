package be.imgn.ecs.docs.examples.providedvalues;

import be.imgn.ecs.Component;

@Component
public interface Sprite {
    float x();

    void x(float x);

    boolean visible();

    void visible(boolean visible);
}
