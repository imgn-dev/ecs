package be.imgn.ecs.tests.changes;

import be.imgn.ecs.Changed;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.tests.changes.components.Meter;
import be.imgn.ecs.tests.components.Position;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// Readers of the changes of `Meter` and `Position`, in a group of their own.
@Singleton
public final class Lookers {

    private final Seen meters = new Seen();
    private final Seen positions = new Seen();

    /// Creates the host.
    @Inject
    public Lookers() {}

    /// Returns the entities whose `Meter` changed.
    ///
    /// @return the record
    public Seen meters() {
        return meters;
    }

    /// Returns the entities whose `Position` changed.
    ///
    /// @return the record
    public Seen positions() {
        return positions;
    }

    @Look
    @Changed(Meter.class)
    void meter(@EntityId long entity) {
        meters.add(entity);
    }

    @Look
    @Changed(Position.class)
    void position(@EntityId long entity) {
        positions.add(entity);
    }
}
