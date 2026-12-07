package be.imgn.ecs.tests;

import be.imgn.ecs.Read;
import be.imgn.ecs.Writes;
import be.imgn.ecs.tests.components.Velocity;
import be.imgn.inject.Inject;

/// A host whose binary name sorts first, with a static nested host whose binary name, `OrderA$Nested`, sorts
/// between `OrderA` and `OrderB`.
public final class OrderA {

    private final Journal journal;

    @Inject
    public OrderA(Journal journal) {
        this.journal = journal;
    }

    @Ordered
    @Writes(Journal.class)
    void omega(@Read Velocity velocity) {
        journal.add("OrderA#omega");
    }

    /// A static nested host.
    public static final class Nested {

        private final Journal journal;

        @Inject
        public Nested(Journal journal) {
            this.journal = journal;
        }

        @Ordered
        @Writes(Journal.class)
        void nested(@Read Velocity velocity) {
            journal.add("OrderA$Nested#nested");
        }
    }
}
