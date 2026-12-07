package be.imgn.ecs.docs.examples.scheduling;

import be.imgn.ecs.Read;
import be.imgn.inject.Inject;

public class Sensors {
    private final Journal journal;

    @Inject
    public Sensors(Journal journal) {
        this.journal = journal;
    }

    @Sense
    void scan(@Read Body body) {
        journal.add("Sensors.scan");
    }
}
