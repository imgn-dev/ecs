package be.imgn.ecs.docs.examples.world;

import be.imgn.ecs.World;

public class Launches {
    @Traffic
    void launch(World world) {
        world.create();
    }
}
