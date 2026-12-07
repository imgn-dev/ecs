package be.imgn.ecs.docs.examples.handlesandactivation;

import be.imgn.ecs.Read;
import be.imgn.ecs.Standalone;

public class Navigation {
    private float reach;

    @Standalone
    void rebuildPaths(@Read Position position, @Read Obstacle obstacle) {
        reach = Math.max(reach, position.x() + obstacle.radius());
    }

    float reach() {
        return reach;
    }
}
