package be.imgn.ecs.docs.examples.modularity;

import be.imgn.inject.Inject;

public class Physics {
    @Inject
    public Physics(Hosts hosts) {
        hosts.created("Physics");
    }

    @Serve
    void drift(Position position) {
        position.x(position.x() + 1);
    }
}
