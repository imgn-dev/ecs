package be.imgn.ecs.docs.examples.systems;

import be.imgn.ecs.Component;

@Component
public interface Age {
    int ticks();

    void ticks(int ticks);
}
