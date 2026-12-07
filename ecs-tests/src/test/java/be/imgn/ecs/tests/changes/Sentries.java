package be.imgn.ecs.tests.changes;

import be.imgn.ecs.Changed;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Interval;
import be.imgn.ecs.Standalone;
import be.imgn.ecs.tests.components.Health;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// Readers of `Health` changes that run on schedules of their own: a grouped one (deactivated by the tests), a
/// standalone one ticked through its handle, and an interval one firing every other tick of half its interval.
@Singleton
public final class Sentries {

    private final Seen watched = new Seen();
    private final Seen alone = new Seen();
    private final Seen periodic = new Seen();

    /// Creates the host.
    @Inject
    public Sentries() {}

    /// Returns what the grouped reader saw.
    ///
    /// @return the record
    public Seen watched() {
        return watched;
    }

    /// Returns what the standalone reader saw.
    ///
    /// @return the record
    public Seen alone() {
        return alone;
    }

    /// Returns what the interval reader saw.
    ///
    /// @return the record
    public Seen periodic() {
        return periodic;
    }

    @Vigil
    @Changed(Health.class)
    void watch(@EntityId long entity) {
        watched.add(entity);
    }

    @Standalone
    @Changed(Health.class)
    void solo(@EntityId long entity) {
        alone.add(entity);
    }

    @Vigil
    @Interval(1f)
    @Changed(Health.class)
    void every(@EntityId long entity) {
        periodic.add(entity);
    }
}
