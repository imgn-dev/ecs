package be.imgn.ecs.tests.changes;

import be.imgn.ecs.Added;
import be.imgn.ecs.After;
import be.imgn.ecs.Changed;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Store;
import be.imgn.ecs.tests.components.Health;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/// Writes `Health` through its store parameter and keeps the store; readers of its changes and additions run after it
/// in the same group, and `review` may try the kept store from its own run.
@Singleton
public final class Clerk {

    private final Seen reviewed = new Seen();
    private final Seen admitted = new Seen();
    private final List<IllegalStateException> refusals = new ArrayList<>();
    private final Health scratch = new Health();
    private long[] targets = {};
    private boolean writeFromReview;
    private @Nullable Store<Health> kept;

    /// Creates the host.
    @Inject
    public Clerk() {}

    /// Sets the entities whose health `record` raises by ten on its next runs.
    ///
    /// @param entities the entities
    public void targets(long... entities) {
        targets = entities.clone();
    }

    /// Makes `review` write each entity it sees through the kept store.
    ///
    /// @param write whether it writes
    public void writeFromReview(boolean write) {
        writeFromReview = write;
    }

    /// Returns the store `record` received, kept past its run.
    ///
    /// @return the store
    public Store<Health> kept() {
        var store = kept;
        if (store == null) {
            throw new IllegalStateException("record has not run");
        }
        return store;
    }

    /// Returns what `review` saw changed.
    ///
    /// @return the record
    public Seen reviewed() {
        return reviewed;
    }

    /// Returns what `admit` saw added.
    ///
    /// @return the record
    public Seen admitted() {
        return admitted;
    }

    /// Returns the refusals `review`'s writes through the kept store met.
    ///
    /// @return the refusals, in order
    public List<IllegalStateException> refusals() {
        return refusals;
    }

    @Records
    void record(Store<Health> healths) {
        kept = healths;
        for (var target : targets) {
            healths.read(target, scratch);
            scratch.points += 10;
            healths.write(target, scratch);
        }
    }

    @Records
    @Changed(Health.class)
    @After(method = "record")
    void review(@EntityId long entity) {
        reviewed.add(entity);
        var store = kept;
        if (writeFromReview && store != null) {
            scratch.points = -1;
            try {
                store.write(entity, scratch);
            } catch (IllegalStateException e) {
                refusals.add(e);
            }
        }
    }

    @Records
    @Added(Health.class)
    @After(method = "record")
    void admit(@EntityId long entity) {
        admitted.add(entity);
    }
}
