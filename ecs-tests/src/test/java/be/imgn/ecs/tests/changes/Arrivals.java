package be.imgn.ecs.tests.changes;

import be.imgn.ecs.Added;
import be.imgn.ecs.After;
import be.imgn.ecs.Changed;
import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Flush;
import be.imgn.ecs.Store;
import be.imgn.ecs.tests.changes.components.Body;
import be.imgn.ecs.tests.changes.components.Prey;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// Adds `Body` before a `@Flush` and after it, with `@Added(Body)` readers on each side of both flush points, a
/// `@Changed(Body)` reader, and an `@Added(Prey)` reader of a tag. In order: `spawn`, `beforeFlush` (the flush point),
/// `afterFlush`, `lateSpawn`, `last`, `reshaped`; the end of the tick is the second flush point.
@Singleton
public final class Arrivals {

    private final Seen beforeFlush = new Seen();
    private final Seen afterFlush = new Seen();
    private final Seen last = new Seen();
    private final Seen reshaped = new Seen();
    private final Seen hunted = new Seen();
    private final Body body = new Body();
    private long[] early = {};
    private long[] late = {};

    /// Creates the host.
    @Inject
    public Arrivals() {}

    /// Sets the entities `spawn` adds a body to on its next run, before the `@Flush`.
    ///
    /// @param entities the entities
    public void early(long... entities) {
        early = entities.clone();
    }

    /// Sets the entities `lateSpawn` adds a body to on its next run, after the `@Flush`.
    ///
    /// @param entities the entities
    public void late(long... entities) {
        late = entities.clone();
    }

    /// Returns what the flush point's own system saw added.
    ///
    /// @return the record
    public Seen beforeFlushSeen() {
        return beforeFlush;
    }

    /// Returns what the reader after the flush point saw added.
    ///
    /// @return the record
    public Seen afterFlushSeen() {
        return afterFlush;
    }

    /// Returns what the last system before the end-of-tick flush saw added.
    ///
    /// @return the record
    public Seen lastSeen() {
        return last;
    }

    /// Returns what the `@Changed(Body)` reader saw.
    ///
    /// @return the record
    public Seen reshapedSeen() {
        return reshaped;
    }

    /// Returns what the `@Added(Prey)` reader saw.
    ///
    /// @return the record
    public Seen huntedSeen() {
        return hunted;
    }

    @Arrive
    void spawn(Commands commands, Store<Body> bodies) {
        for (var entity : early) {
            body.radius = entity;
            bodies.add(commands, entity, body);
        }
        early = new long[0];
    }

    @Arrive
    @Flush
    @Added(Body.class)
    @After(method = "spawn")
    void beforeFlush(@EntityId long entity) {
        beforeFlush.add(entity);
    }

    @Arrive
    @Added(Body.class)
    @After(method = "beforeFlush")
    void afterFlush(@EntityId long entity) {
        afterFlush.add(entity);
    }

    @Arrive
    @After(method = "afterFlush")
    void lateSpawn(Commands commands, Store<Body> bodies) {
        for (var entity : late) {
            body.radius = -entity;
            bodies.add(commands, entity, body);
        }
        late = new long[0];
    }

    @Arrive
    @Added(Body.class)
    @After(method = "lateSpawn")
    void last(@EntityId long entity) {
        last.add(entity);
    }

    @Arrive
    @Changed(Body.class)
    @After(method = "last")
    void reshaped(@EntityId long entity) {
        reshaped.add(entity);
    }

    @Arrive
    @Added(Prey.class)
    void hunted(@EntityId long entity) {
        hunted.add(entity);
    }
}
