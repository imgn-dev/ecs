package be.imgn.ecs.tests.changes;

import be.imgn.ecs.Changed;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.tests.components.Health;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// Provides a [Gust] that changes on every run, consumed by a reader of `Health` changes: provided values are never
/// stamped, so the reader sees only what changed in `Health`.
@Singleton
public final class Weathervane {

    private final Seen felt = new Seen();
    private float gust;
    private float lastFelt;

    /// Creates the host.
    @Inject
    public Weathervane() {}

    /// Returns what `feel` saw.
    ///
    /// @return the record
    public Seen felt() {
        return felt;
    }

    /// Returns the last gust `blow` provided.
    ///
    /// @return the gust
    public float gust() {
        return gust;
    }

    /// Returns the last gust `feel` received.
    ///
    /// @return the gust
    public float lastFelt() {
        return lastFelt;
    }

    @Breeze
    @Gust
    float blow() {
        return ++gust;
    }

    @Breeze
    @Changed(Health.class)
    void feel(@Gust float strength, @EntityId long entity) {
        lastFelt = strength;
        felt.add(entity);
    }
}
