package be.imgn.ecs.tests.changes;

import be.imgn.ecs.EntityId;
import be.imgn.ecs.tests.components.Health;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.HashSet;
import java.util.Set;

/// Lowers the health of chosen entities on every run of its group.
@Singleton
public final class Injuries {

    private final Set<Long> victims = new HashSet<>();

    /// Creates the host.
    @Inject
    public Injuries() {}

    /// Sets the entities `hurt` injures on its next runs.
    ///
    /// @param entities the entities, none to stop
    public void victims(long... entities) {
        victims.clear();
        for (var entity : entities) {
            victims.add(entity);
        }
    }

    @Fight
    void hurt(Health health, @EntityId long entity) {
        if (victims.contains(entity)) {
            health.points--;
        }
    }
}
