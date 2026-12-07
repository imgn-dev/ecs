package be.imgn.ecs.tests.kinds;

import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Crate;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// A no-entity system that calls one of the store's immediate structural methods, which a tick refuses.
@Singleton
public final class Tamperer {

    /// The immediate structural calls.
    public enum Call {
        /// `add(entity, value)`.
        ADD_VALUE,
        /// `add(entity)`.
        ADD,
        /// `remove(entity)`.
        REMOVE
    }

    private final Crate crate;
    private Call call = Call.ADD;
    private long entity;

    @Inject
    public Tamperer(World world) {
        crate = world.newValue(Crate.class);
    }

    /// Sets the call the next run makes, and its entity.
    ///
    /// @param call the call
    /// @param entity the entity
    public void prepare(Call call, long entity) {
        this.call = call;
        this.entity = entity;
    }

    @Tampering
    void tamper(Store<Crate> crates) {
        if (call == Call.ADD_VALUE) {
            crates.add(entity, crate);
        } else if (call == Call.ADD) {
            crates.add(entity);
        } else {
            crates.remove(entity);
        }
    }
}
