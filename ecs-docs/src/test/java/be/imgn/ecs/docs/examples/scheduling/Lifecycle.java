package be.imgn.ecs.docs.examples.scheduling;

import be.imgn.ecs.PostUpdate;
import be.imgn.ecs.PreUpdate;
import be.imgn.ecs.Read;
import be.imgn.ecs.Update;
import be.imgn.inject.Inject;

public class Lifecycle {
    private final Journal journal;

    @Inject
    public Lifecycle(Journal journal) {
        this.journal = journal;
    }

    @PreUpdate
    void input(@Read Beacon beacon) {
        journal.add("input");
    }

    @Update
    void simulate(@Read Beacon beacon) {
        journal.add("simulate");
    }

    @PostUpdate
    void resolve(@Read Beacon beacon) {
        journal.add("resolve");
    }

    @LateUpdate
    void follow(@Read Beacon beacon) {
        journal.add("follow");
    }
}
