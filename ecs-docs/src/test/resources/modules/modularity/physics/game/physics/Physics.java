package game.physics;

import be.imgn.ecs.Update;
import game.physics.components.Velocity;

public class Physics {
    public Physics() {}

    @Update
    void damp(Velocity velocity) {
        velocity.dx(velocity.dx() * 0.99f);
    }
}
