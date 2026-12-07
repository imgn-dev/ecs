package be.imgn.ecs.spi;

import be.imgn.ecs.Commands;

/// The world's side of the generated stores: one instance per world, shared by all its stores.
///
/// Generated `$C$$Store` classes call it with ids they received from the engine, which it does not check again. Its
/// single implementation is the engine's.
///
/// @since 0.1.0
public abstract class StoreSupport {

    // The world's change counter, padded: once the engine has workers, every participant advances it.
    private final ChangeCounter counter = new PaddedCounter();

    /// Creates the store support; engine-only.
    ///
    /// @since 0.1.0
    protected StoreSupport() {}

    /// Returns the world's change counter, the stamp a world-owned store's write gives a changed row.
    ///
    /// @return the counter's current value
    /// @since 0.1.0
    public final int counter() {
        return counter.get();
    }

    /// Advances the world's change counter; for systems' starts and the engine.
    ///
    /// @return the counter's new value
    /// @since 0.1.0
    protected final int advance() {
        return counter.advance();
    }

    /// Sets the world's change counter; engine-only, for tests of the wrap-around.
    ///
    /// @param value the counter's new value
    /// @since 0.1.0
    protected final void seed(int value) {
        counter.seed(value);
    }

    /// Makes the change counter atomic, for an engine whose workers advance it too; engine-only, once, when the engine
    /// is built, before any tick.
    ///
    /// @since 0.1.0
    protected final void concurrentCounter() {
        counter.atomic(true);
    }

    /// Decodes and checks a handle, and returns where the entity's row is.
    ///
    /// @param entity the entity's handle
    /// @return the table id in the high 32 bits, the row in the low 32 bits
    /// @throws IllegalArgumentException if the handle is provisional, or if the entity is not alive
    /// @since 0.1.0
    public abstract long locate(long entity);

    /// Returns a table by id; the id comes from [#locate(long)] and is not checked.
    ///
    /// @param tableId the table's id
    /// @return the table
    /// @since 0.1.0
    public abstract Table table(int tableId);

    /// Returns the exception thrown when an entity lacks a component; the caller throws it.
    ///
    /// @param entity the entity's handle
    /// @param componentId the component's id
    /// @return the exception, naming the entity and the component
    /// @since 0.1.0
    public abstract IllegalArgumentException missing(long entity, int componentId);

    /// Tells whether an entity has a component.
    ///
    /// @param entity the entity's handle
    /// @param componentId the component's id
    /// @return `true` if the entity is alive and has the component; `false` for a dead or stale handle
    /// @throws IllegalArgumentException if the handle is provisional
    /// @since 0.1.0
    public abstract boolean has(long entity, int componentId);

    /// Records the addition of a component and returns the buffer's table of that component, whose last row is
    /// where the caller copies the value: a table holding the component alone, one row per recorded addition.
    ///
    /// @param commands the running system's buffer
    /// @param entity a real handle, or a provisional handle of the current flush
    /// @param componentId the component's id
    /// @return the buffer's table of the component, its last row the addition's
    /// @throws IllegalStateException if the buffer's system is not running
    /// @throws IllegalArgumentException if a real handle is not alive, or if a provisional handle is stale
    /// @since 0.1.0
    public abstract Table record(Commands commands, long entity, int componentId);

    /// Drops the addition [#record(Commands, long, int)] just recorded, when copying its value threw.
    ///
    /// @param commands the buffer the addition was recorded on
    /// @since 0.1.0
    public abstract void unrecord(Commands commands);

    /// Records the removal of a component.
    ///
    /// @param commands the running system's buffer
    /// @param entity a real handle, or a provisional handle of the current flush
    /// @param componentId the component's id
    /// @throws IllegalStateException if the buffer's system is not running
    /// @throws IllegalArgumentException if a real handle is not alive, or if a provisional handle is stale
    /// @since 0.1.0
    public abstract void recordRemove(Commands commands, long entity, int componentId);

    /// Checks a provisional handle found in an [be.imgn.ecs.EntityRef] member of a value just recorded into a buffer;
    /// generated code calls it only for a handle with bit 63 set.
    ///
    /// @param commands the buffer the value was recorded into
    /// @param handle the provisional handle
    /// @throws IllegalArgumentException if the handle is outside its buffer's accepted range: kept from an earlier
    /// flush, or never issued
    /// @since 0.1.0
    public abstract void checkReference(Commands commands, long handle);

    /// Returns the most recently linked source of a target in a relationship's reverse index.
    ///
    /// @param componentId the relationship component's id
    /// @param target the target's handle
    /// @return the first source, or `0L` if the target has none, is dead, or its index was reused
    /// @throws IllegalArgumentException if the handle is provisional
    /// @since 0.1.0
    public abstract long firstSource(int componentId, long target);

    /// Returns the source after a source in its target's list of a relationship's reverse index.
    ///
    /// @param componentId the relationship component's id
    /// @param source the source's handle
    /// @return the next source, or `0L` at the end of the list
    /// @throws IllegalArgumentException if the handle is provisional, if the source is not alive, or if it is not
    /// linked under a target
    /// @since 0.1.0
    public abstract long nextSource(int componentId, long source);

    /// Returns a component's default instance, which the caller only reads.
    ///
    /// @param componentId the component's id
    /// @return the detached value holding the component's defaults
    /// @since 0.1.0
    public abstract Object defaults(int componentId);

    /// Adds a component with a value, immediately: a present component is overwritten in place. If reading the
    /// value throws, the entity is left as it was.
    ///
    /// @param entity the entity's handle
    /// @param componentId the component's id
    /// @param value an instance of the component type
    /// @throws IllegalArgumentException if the handle is provisional, or if the entity is not alive
    /// @since 0.1.0
    public abstract void addValue(long entity, int componentId, Object value);

    /// Adds a tag, or a component with its default values, immediately: a present component is overwritten in
    /// place.
    ///
    /// @param entity the entity's handle
    /// @param componentId the component's id
    /// @throws IllegalArgumentException if the handle is provisional, or if the entity is not alive
    /// @since 0.1.0
    public abstract void addDefault(long entity, int componentId);

    /// Removes a component, immediately; nothing happens if the entity does not have it.
    ///
    /// @param entity the entity's handle
    /// @param componentId the component's id
    /// @throws IllegalArgumentException if the handle is provisional, or if the entity is not alive
    /// @since 0.1.0
    public abstract void remove(long entity, int componentId);

    /// Tells whether an observer of the world is running, during which structural changes are refused: an observer
    /// records them through its own `Commands`.
    ///
    /// @return `true` while an observer runs
    /// @since 0.1.0
    public abstract boolean observing();

    /// Tells whether a tick of the world's engine is running.
    ///
    /// @return `true` during a tick
    /// @since 0.1.0
    public abstract boolean ticking();

    /// Tells whether the world's structure is frozen: during a tick, or while a cursor opened between ticks is open.
    ///
    /// @return `true` while structural changes are refused
    /// @since 0.1.0
    public abstract boolean frozen();
}
