package be.imgn.ecs.tests.changes;

import be.imgn.ecs.Added;
import be.imgn.ecs.Changed;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.tests.components.Health;
import be.imgn.ecs.tests.components.Position;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// Change readers that throw on the first entity they see while armed, each the only system of its group.
@Singleton
public final class Fragility {

    private final Seen added = new Seen();
    private final Seen moved = new Seen();
    private boolean armed;

    /// Creates the host.
    @Inject
    public Fragility() {}

    /// Arms or disarms both readers.
    ///
    /// @param armed whether they throw
    public void armed(boolean armed) {
        this.armed = armed;
    }

    /// Returns what `added` saw, the entity it threw on included.
    ///
    /// @return the record
    public Seen addedSeen() {
        return added;
    }

    /// Returns what `moved` saw, the entity it threw on included.
    ///
    /// @return the record
    public Seen movedSeen() {
        return moved;
    }

    @Fragile
    @Added(Health.class)
    void added(@EntityId long entity) {
        added.add(entity);
        if (armed) {
            throw new IllegalStateException("added failed at " + entity);
        }
    }

    @Brittle
    @Changed(Position.class)
    void moved(@EntityId long entity) {
        moved.add(entity);
        if (armed) {
            throw new IllegalStateException("moved failed at " + entity);
        }
    }
}
