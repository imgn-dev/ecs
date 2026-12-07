package be.imgn.ecs;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;

import be.imgn.ecs.spi.StoreSupport;
import org.jspecify.annotations.Nullable;

/// Random access to one component of any entity, and its structural changes, generated for each component as the
/// final `$C$$Store`.
///
/// Values are copied in and out through the component's own members, so `into`, `from` and `value` may be any
/// instance of `C`: a [World#newValue(Class)] value, a `new` instance of a component class, or the user's own
/// implementation of a component interface. On a tag (a component storing nothing), [#read(long, Object)],
/// [#read(Cursor, Object)] and [#write(long, Object)] copy nothing after checking that the entity has the tag.
///
/// A system receives a store as a parameter: `Store<C>` writes, `@Read Store<C>` only reads. Such a store belongs
/// to its system: its writes are legal only while that system runs, its reads at any time. Its recordings, like every
/// recording, are legal only while the [Commands] they record into records: its system runs, or, for
/// [World#commands()], a cursor opened between ticks is open. Code outside systems obtains one store per
/// component from [World#store(Class)], usable only between ticks.
///
/// The immediate structural calls ([#add(long, Object)], [#add(long)], [#remove(long)]) behave like the world's:
/// legal between ticks only, while no cursor is open, on every store. During a tick, structural changes go through
/// [Commands]; while a cursor is open, through [World#commands()].
///
/// @param <C> the component type
/// @since 0.1.0
public abstract class Store<C> {

    private final StoreSupport support;
    private final int componentId;
    private final boolean readOnly;
    private final @Nullable Commands owner;

    /// Creates a store; for generated subclasses.
    ///
    /// @param support the world's store support
    /// @param componentId the component's id in that world
    /// @param readOnly whether the store only reads (a `@Read Store<C>` parameter)
    /// @param owner the buffer of the system the store is handed to, or `null` for the store of
    /// [World#store(Class)]
    /// @throws NullPointerException if `support` is `null`
    /// @throws IllegalArgumentException if `componentId` is negative
    /// @since 0.1.0
    protected Store(StoreSupport support, int componentId, boolean readOnly, @Nullable Commands owner) {
        this.support = requireNonNull(support, "support");
        checkArgument(componentId >= 0, "componentId must not be negative");
        this.componentId = componentId;
        this.readOnly = readOnly;
        this.owner = owner;
    }

    /// Returns the world's store support.
    ///
    /// @return the store support
    /// @since 0.1.0
    protected final StoreSupport support() {
        return support;
    }

    /// Returns the component's id in the world.
    ///
    /// @return the component id
    /// @since 0.1.0
    protected final int componentId() {
        return componentId;
    }

    /// Tells whether the store was handed to a system, which carries the system's start to stamp its writes with;
    /// a store from [World#store(Class)] stamps with the world's counter.
    ///
    /// @return `true` for a system's store
    /// @since 0.1.0
    protected final boolean owned() {
        return owner != null;
    }

    /// Checks that the store may be used now: the store of [World#store(Class)] may not be used during a tick.
    ///
    /// @throws IllegalStateException if this store has no owner and a tick is running
    /// @since 0.1.0
    protected final void checkAccess() {
        if (owner == null && support.ticking()) {
            throw new IllegalStateException(
                    "A store from World.store cannot be used during a tick; take it as a system parameter");
        }
    }

    /// Checks that the store writes: a `@Read` store does not.
    ///
    /// @throws IllegalStateException if this store is read-only
    /// @since 0.1.0
    protected final void checkWritable() {
        if (readOnly) {
            throw new IllegalStateException("A @Read store cannot write or record changes");
        }
    }

    /// Checks that the store's system is running, if the store has one.
    ///
    /// @throws IllegalStateException if this store belongs to a system that is not running
    /// @since 0.1.0
    protected final void checkOwnerRunning() {
        if (owner != null && !owner.recording()) {
            throw new IllegalStateException(
                    "A system's store writes only while its system runs; between ticks, write through World.store");
        }
    }

    /// Checks that a structural change may be applied now: never from an observer, never during a tick, nor while a
    /// cursor opened between ticks is open.
    ///
    /// @throws IllegalStateException if an observer is running, if a tick is running, or if a cursor opened between
    /// ticks is open
    /// @since 0.1.0
    protected final void checkStructural() {
        if (support.observing()) {
            throw new IllegalStateException(
                    "Structural Store calls cannot be made from an observer; record them through the observer's"
                            + " Commands");
        }
        if (support.frozen()) {
            throw new IllegalStateException(
                    support.ticking()
                            ? "Structural changes are frozen during a tick; record them through Commands"
                            : "Structural changes are frozen while a cursor is open; record them through"
                                    + " World.commands()");
        }
    }

    /// Copies an entity's component into a value.
    ///
    /// @param entity the entity's handle
    /// @param into the value receiving the component's stored members
    /// @throws NullPointerException if `into` is `null`
    /// @throws IllegalArgumentException if the handle is provisional or not alive, or if the entity lacks the
    /// component
    /// @throws IllegalStateException if this is a store of [World#store(Class)] and a tick is running
    /// @since 0.1.0
    public abstract void read(long entity, C into);

    /// Copies the component of the entity a cursor is on into a value, without looking the entity up.
    ///
    /// The store keeps the columns of the table it last read through a cursor, and fetches them again only when the
    /// cursor is in another table, or the table's arrays were replaced since: consecutive reads in one table
    /// cost no column lookup.
    ///
    /// @param cursor a cursor on an entity
    /// @param into the value receiving the component's stored members
    /// @throws NullPointerException if `cursor` or `into` is `null`
    /// @throws IllegalStateException if the cursor is not on an entity, or if this is a store of
    /// [World#store(Class)] and a tick is running
    /// @throws IllegalArgumentException if the entity lacks the component
    /// @since 0.1.0
    public abstract void read(Cursor cursor, C into);

    /// Copies a value into an entity's component, immediately; not a structural change.
    ///
    /// @param entity the entity's handle
    /// @param from the value whose stored members are copied
    /// @throws NullPointerException if `from` is `null`
    /// @throws IllegalArgumentException if the handle is provisional or not alive, or if the entity lacks the
    /// component
    /// @throws IllegalStateException if the store is read-only, if it belongs to a system that is not running, or
    /// if it is a store of [World#store(Class)] and a tick is running
    /// @since 0.1.0
    public abstract void write(long entity, C from);

    /// Tells whether an entity has the component.
    ///
    /// @param entity the entity's handle
    /// @return `true` if the entity is alive and has the component; `false` for a dead or stale handle
    /// @throws IllegalArgumentException if the handle is provisional
    /// @throws IllegalStateException if this is a store of [World#store(Class)] and a tick is running
    /// @since 0.1.0
    public abstract boolean has(long entity);

    /// Records the addition of the component with a value, copied into the buffer now; at the flush, a present
    /// component is overwritten in place.
    ///
    /// @param commands the running system's buffer
    /// @param entity a real handle, or a provisional handle of the current flush
    /// @param value the value whose stored members are copied
    /// @throws NullPointerException if `commands` or `value` is `null`
    /// @throws IllegalStateException if the store is read-only, or if the buffer's system is not running
    /// @throws IllegalArgumentException if a real handle is not alive, or if a provisional handle is stale
    /// @since 0.1.0
    public abstract void add(Commands commands, long entity, C value);

    /// Records the addition of a tag, or of the component with its default values.
    ///
    /// @param commands the running system's buffer
    /// @param entity a real handle, or a provisional handle of the current flush
    /// @throws NullPointerException if `commands` is `null`
    /// @throws IllegalStateException if the store is read-only, or if the buffer's system is not running
    /// @throws IllegalArgumentException if a real handle is not alive, or if a provisional handle is stale
    /// @since 0.1.0
    public abstract void add(Commands commands, long entity);

    /// Adds the component with a value, immediately; a present component is overwritten in place. If reading the
    /// value throws, the entity is left as it was.
    ///
    /// @param entity the entity's handle
    /// @param value the value whose stored members are copied
    /// @throws NullPointerException if `value` is `null`
    /// @throws IllegalArgumentException if the handle is provisional or not alive
    /// @throws IllegalStateException if the store is read-only, if an observer is running, if a tick is running, or
    /// if a cursor opened between ticks is open
    /// @since 0.1.0
    public abstract void add(long entity, C value);

    /// Adds a tag, or the component with its default values, immediately; a present component is overwritten in
    /// place, and a present tag is left as it is.
    ///
    /// @param entity the entity's handle
    /// @throws IllegalArgumentException if the handle is provisional or not alive
    /// @throws IllegalStateException if the store is read-only, if an observer is running, if a tick is running, or
    /// if a cursor opened between ticks is open
    /// @since 0.1.0
    public abstract void add(long entity);

    /// Records the removal of the component; at the flush, removing an absent component has no effect.
    ///
    /// @param commands the running system's buffer
    /// @param entity a real handle, or a provisional handle of the current flush
    /// @throws NullPointerException if `commands` is `null`
    /// @throws IllegalStateException if the store is read-only, or if the buffer's system is not running
    /// @throws IllegalArgumentException if a real handle is not alive, or if a provisional handle is stale
    /// @since 0.1.0
    public abstract void remove(Commands commands, long entity);

    /// Removes the component, immediately; nothing happens if the entity does not have it.
    ///
    /// @param entity the entity's handle
    /// @throws IllegalArgumentException if the handle is provisional or not alive
    /// @throws IllegalStateException if the store is read-only, if an observer is running, if a tick is running, or
    /// if a cursor opened between ticks is open
    /// @since 0.1.0
    public abstract void remove(long entity);
}
