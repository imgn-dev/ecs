package be.imgn.ecs.docs.examples.changedetection;

import be.imgn.ecs.Added;
import be.imgn.ecs.EntityId;

public class Announcer {
    private long latest;

    @Display
    @Added(Enemy.class)
    void announce(@EntityId long entity) {
        latest = entity;
    }

    long latest() {
        return latest;
    }
}
