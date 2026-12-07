package be.imgn.ecs.tests.templates;

import be.imgn.ecs.Added;
import be.imgn.ecs.Changed;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Read;
import be.imgn.ecs.Writes;
import be.imgn.ecs.tests.components.Enemy;
import be.imgn.ecs.tests.components.Health;
import be.imgn.ecs.tests.components.Position;
import be.imgn.inject.Inject;

/// Change-filtered systems of `@Wave` over the goblins: enemies added, a tracked tag of the template, and healths
/// changed, a tracked data component of it.
public final class Muster {

    private final Logbook logbook;

    /// Creates the host.
    ///
    /// @param logbook the logbook
    @Inject
    public Muster(Logbook logbook) {
        this.logbook = logbook;
    }

    @Wave
    @Added(Enemy.class)
    @Writes(Logbook.class)
    void enlisted(@Read Position position, @EntityId long entity) {
        logbook.add("enlisted " + entity + " " + position.x());
    }

    @Wave
    @Changed(Health.class)
    @Writes(Logbook.class)
    void checked(@Read Health health, @EntityId long entity) {
        logbook.add("health " + entity + " " + health.points);
    }
}
