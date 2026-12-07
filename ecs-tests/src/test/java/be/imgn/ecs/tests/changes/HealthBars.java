package be.imgn.ecs.tests.changes;

import be.imgn.ecs.Changed;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Read;
import be.imgn.ecs.tests.changes.components.HealthBar;
import be.imgn.ecs.tests.components.Health;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The milestone's `HealthBars`, in a group of its own: it resizes the bars of entities whose health changed.
@Singleton
public final class HealthBars {

    private final Seen refreshed = new Seen();

    /// Creates the host.
    @Inject
    public HealthBars() {}

    /// Returns the entities `refresh` saw.
    ///
    /// @return the record
    public Seen refreshed() {
        return refreshed;
    }

    @Refresh
    @Changed(Health.class)
    void refresh(@Read Health health, HealthBar bar, @EntityId long entity) {
        bar.width = health.points * 0.5f;
        refreshed.add(entity);
    }
}
