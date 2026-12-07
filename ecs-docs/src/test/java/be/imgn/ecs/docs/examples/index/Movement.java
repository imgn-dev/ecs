package be.imgn.ecs.docs.examples.index;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Read;
import be.imgn.ecs.Update;

public class Movement {
    @Update
    void move(Position position, @Read Velocity velocity, @Delta float delta) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }
}
