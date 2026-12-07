package be.imgn.ecs.docs.examples.modularity;

import be.imgn.ecs.Read;
import be.imgn.inject.Inject;

public class Renderer {
    @Inject
    public Renderer(Hosts hosts) {
        hosts.created("Renderer");
    }

    @Show
    void draw(@Read Position position) {}
}
