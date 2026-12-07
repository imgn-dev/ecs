package be.imgn.ecs.docs.examples.scheduling;

import be.imgn.ecs.Read;
import be.imgn.inject.Inject;

public class Motion {
    private final Journal journal;

    @Inject
    public Motion(Journal journal) {
        this.journal = journal;
    }

    @Simulation
    void move(@Read Body body) {
        journal.add("Motion.move");
    }

    @Simulation
    void drag(@Read Body body) {
        journal.add("Motion.drag");
    }
}
