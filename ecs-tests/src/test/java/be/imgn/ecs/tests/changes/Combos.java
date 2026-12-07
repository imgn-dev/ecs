package be.imgn.ecs.tests.changes;

import be.imgn.ecs.Added;
import be.imgn.ecs.Changed;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.tests.changes.components.Body;
import be.imgn.ecs.tests.changes.components.HealthBar;
import be.imgn.ecs.tests.components.Health;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// Change filters combined: `@Changed` and `@Added` on one method (AND), two components in one `@Changed` (OR).
@Singleton
public final class Combos {

    private final Seen both = new Seen();
    private final Seen either = new Seen();

    /// Creates the host.
    @Inject
    public Combos() {}

    /// Returns what the AND of both annotations saw.
    ///
    /// @return the record
    public Seen bothSeen() {
        return both;
    }

    /// Returns what the OR within one annotation saw.
    ///
    /// @return the record
    public Seen eitherSeen() {
        return either;
    }

    @Combine
    @Changed(Health.class)
    @Added(Body.class)
    void both(@EntityId long entity) {
        both.add(entity);
    }

    @Combine
    @Changed({Health.class, HealthBar.class})
    void either(@EntityId long entity) {
        either.add(entity);
    }
}
