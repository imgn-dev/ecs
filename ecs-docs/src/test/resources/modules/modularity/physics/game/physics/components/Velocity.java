package game.physics.components;

import be.imgn.ecs.Component;

@Component
public interface Velocity {
    float dx();

    void dx(float dx);
}
