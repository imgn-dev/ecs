package be.imgn.ecs;

import be.imgn.ecs.spi.StoreSupport;
import org.jspecify.annotations.Nullable;

/// The store of a [Relation] component, which also walks the reverse index: the sources of a target, most recently
/// linked first.
///
/// ```java
/// for (long child = children.firstSource(parent); child != 0L; child = children.nextSource(child)) {
///     ...
/// }
/// ```
///
/// A walk keeps no state besides the handle in hand, so walks nest and recurse. As a system or observer parameter,
/// `RelationStore<C>` writes and `@Read RelationStore<C>` reads, like [Store]; between ticks, loop code takes it from
/// [World#relationStore(Class)]. The walk methods read, so they follow the read rules of [Store].
///
/// @param <C> the relationship component type
/// @since 0.1.0
public abstract class RelationStore<C> extends Store<C> {

    /// Creates a relationship store; for generated subclasses.
    ///
    /// @param support the world's store support
    /// @param componentId the component's id in that world
    /// @param readOnly whether the store only reads (a `@Read RelationStore<C>` parameter)
    /// @param owner the buffer of the system the store is handed to, or `null` for the store of
    /// [World#store(Class)]
    /// @throws NullPointerException if `support` is `null`
    /// @throws IllegalArgumentException if `componentId` is negative
    /// @since 0.1.0
    protected RelationStore(StoreSupport support, int componentId, boolean readOnly, @Nullable Commands owner) {
        super(support, componentId, readOnly, owner);
    }

    /// Returns the most recently linked source of a target.
    ///
    /// @param target the target's handle
    /// @return the first source, or `0L` if the target has none, is dead, or its index was reused
    /// @throws IllegalArgumentException if the handle is provisional
    /// @throws IllegalStateException if this is a store of [World#store(Class)] and a tick is running
    /// @since 0.1.0
    public final long firstSource(long target) {
        checkAccess();
        return support().firstSource(componentId(), target);
    }

    /// Returns the source after a source in its target's list.
    ///
    /// @param source a source's handle, from [#firstSource(long)] or this method
    /// @return the next source, or `0L` at the end of the list
    /// @throws IllegalArgumentException if the handle is provisional, if the source is not alive, or if it is not
    /// linked under a target
    /// @throws IllegalStateException if this is a store of [World#store(Class)] and a tick is running
    /// @since 0.1.0
    public final long nextSource(long source) {
        checkAccess();
        return support().nextSource(componentId(), source);
    }
}
