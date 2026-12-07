package be.imgn.ecs.docs.examples.scheduling;

import be.imgn.ecs.Component;

@Component
public interface Beacon {
    int value();

    void value(int value);
}
