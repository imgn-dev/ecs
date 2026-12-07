package be.imgn.ecs.docs.examples.scheduling;

import be.imgn.ecs.Before;
import be.imgn.ecs.Read;
import be.imgn.inject.Inject;

public class Steering {
    private final Journal journal;

    @Inject
    public Steering(Journal journal) {
        this.journal = journal;
    }

    @Simulation
    @Before(Motion.class)
    void steer(@Read Body body) {
        journal.add("Steering.steer");
    }
}
