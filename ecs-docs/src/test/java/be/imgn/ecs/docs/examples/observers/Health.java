package be.imgn.ecs.docs.examples.observers;

import be.imgn.ecs.Component;

@Component
public interface Health {
    int points();

    void points(int points);
}
