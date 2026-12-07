package be.imgn.ecs.docs.examples.systems;

import be.imgn.ecs.Standalone;

public class Teleports {
    @Standalone
    void home(Position position) {
        position.x(0);
        position.y(0);
    }
}
