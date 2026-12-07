package be.imgn.ecs.docs.examples.scheduling;

import be.imgn.ecs.After;
import be.imgn.ecs.Read;
import be.imgn.inject.Inject;

public class Collisions {
    private final Journal journal;

    @Inject
    public Collisions(Journal journal) {
        this.journal = journal;
    }

    @Simulation
    @After(method = "detect")
    void resolve(@Read Body body) {
        journal.add("Collisions.resolve");
    }

    @Simulation
    @After(Motion.class)
    void detect(@Read Body body) {
        journal.add("Collisions.detect");
    }
}
