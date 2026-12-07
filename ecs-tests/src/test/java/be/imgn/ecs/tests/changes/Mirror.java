package be.imgn.ecs.tests.changes;

import be.imgn.ecs.Changed;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.tests.components.Health;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// A system that writes every `Health` it sees changed: it never sees its own writes.
@Singleton
public final class Mirror {

    private final Seen seen = new Seen();

    /// Creates the host.
    @Inject
    public Mirror() {}

    /// Returns what `admire` saw.
    ///
    /// @return the record
    public Seen seen() {
        return seen;
    }

    @Reflect
    @Changed(Health.class)
    void admire(Health health, @EntityId long entity) {
        seen.add(entity);
        health.points++;
    }
}
