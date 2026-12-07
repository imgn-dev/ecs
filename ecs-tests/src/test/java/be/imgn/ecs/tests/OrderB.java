package be.imgn.ecs.tests;

import be.imgn.ecs.Read;
import be.imgn.ecs.Writes;
import be.imgn.ecs.tests.components.Velocity;
import be.imgn.inject.Inject;

/// A host whose systems are declared out of alphabetical order: they run in declaration order, after `OrderA`'s.
public final class OrderB {

    private final Journal journal;

    @Inject
    public OrderB(Journal journal) {
        this.journal = journal;
    }

    @Ordered
    @Writes(Journal.class)
    void zeta(@Read Velocity velocity) {
        journal.add("OrderB#zeta");
    }

    @Ordered
    @Writes(Journal.class)
    void alpha(@Read Velocity velocity) {
        journal.add("OrderB#alpha");
    }
}
