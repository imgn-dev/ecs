package be.imgn.ecs.docs.examples.parallelism;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Read;

public class Movement {
    @Sim
    void move(Position position, @Read Velocity velocity, @Delta float delta) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }
}
