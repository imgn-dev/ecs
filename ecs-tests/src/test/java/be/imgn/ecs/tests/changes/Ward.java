package be.imgn.ecs.tests.changes;

import be.imgn.ecs.After;
import be.imgn.ecs.Before;
import be.imgn.ecs.Changed;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.tests.components.Health;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.HashSet;
import java.util.Set;

/// A writer of `Health` with a reader of its changes ordered before it and one ordered after it, in one group.
@Singleton
public final class Ward {

    private final Seen early = new Seen();
    private final Seen late = new Seen();
    private final Set<Long> patients = new HashSet<>();

    /// Creates the host.
    @Inject
    public Ward() {}

    /// Sets the entities whose health `treat` raises on its next runs.
    ///
    /// @param entities the entities, none to stop treating
    public void prescribe(long... entities) {
        patients.clear();
        for (var entity : entities) {
            patients.add(entity);
        }
    }

    /// Returns what the reader ordered before the writer saw.
    ///
    /// @return the record
    public Seen early() {
        return early;
    }

    /// Returns what the reader ordered after the writer saw.
    ///
    /// @return the record
    public Seen late() {
        return late;
    }

    @Clinic
    @Changed(Health.class)
    @Before(method = "treat")
    void before(@EntityId long entity) {
        early.add(entity);
    }

    @Clinic
    void treat(Health health, @EntityId long entity) {
        if (patients.contains(entity)) {
            health.points++;
        }
    }

    @Clinic
    @Changed(Health.class)
    @After(method = "treat")
    void after(@EntityId long entity) {
        late.add(entity);
    }
}
