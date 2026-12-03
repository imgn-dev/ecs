package be.imgn.ecs;

/// The entities and their components.
///
/// An entity is a `long` handle, never `0L`: a handle stays valid until the entity is destroyed, and a destroyed
/// entity's handle is never alive again, even once its slot is reused. A provisional handle from
/// [Commands#create()] (bit 63 set) is not an entity yet: every call taking a handle rejects it.
///
/// Calls between ticks take effect immediately. During a tick the world's structure is frozen: the structural calls
/// (`create`, `destroy`, both `add`s, `remove`, `store` and `trim`) throw [IllegalStateException], and systems
/// record their structural changes on [Commands] instead.
///
/// @since 0.1.0
public interface World {

    /// Creates an entity without components.
    ///
    /// @return the new entity's handle
    /// @throws IllegalStateException if a tick is running
    /// @since 0.1.0
    long create();

    /// Destroys an entity and its components; its handle is never alive again.
    ///
    /// @param entity the entity's handle
    /// @throws IllegalArgumentException if the handle is provisional, or if the entity is not alive
    /// @throws IllegalStateException if a tick is running
    /// @since 0.1.0
    void destroy(long entity);

    /// Adds a component to an entity, copying the value's stored members into the entity's row; if the entity
    /// already has the component, its value is overwritten in place.
    ///
    /// The value may be any instance of a component type: a value from [#newValue(Class)], an instance of a
    /// component class or of its subclass, or the user's own implementation of a component interface. Its class is
    /// resolved to its component type once per class, through a `ClassValue`. The copy is shallow (references are
    /// copied, not the objects they point to), and the value is not kept. If reading the value throws (a getter of
    /// the user's own implementation), the exception propagates and the entity is left as it was. A tag (a
    /// component storing nothing) is added with any instance of its type, and adding a present tag has no effect.
    ///
    /// @param entity the entity's handle
    /// @param component the component value to copy
    /// @throws NullPointerException if `component` is `null`
    /// @throws IllegalArgumentException if the value's class is not a component, or is two components at once, if
    /// the handle is provisional, or if the entity is not alive
    /// @throws IllegalStateException if a tick is running
    /// @since 0.1.0
    void add(long entity, Object component);

    /// Adds a tag, or a component with its default values, to an entity; a present component is overwritten with
    /// its default values, and adding a present tag has no effect.
    ///
    /// The default values are what the component's constructor produces, zeros for an interface's accessors, as in
    /// [#newValue(Class)]; they are copied from a value the world keeps, so the call allocates nothing.
    ///
    /// @param entity the entity's handle
    /// @param component the component type itself (not a subclass or an implementation of it)
    /// @throws NullPointerException if `component` is `null`
    /// @throws IllegalArgumentException if `component` is not a component type, if the handle is provisional, or if
    /// the entity is not alive
    /// @throws IllegalStateException if a tick is running
    /// @since 0.1.0
    void add(long entity, Class<?> component);

    /// Removes a component from an entity; nothing happens if the entity does not have it.
    ///
    /// @param entity the entity's handle
    /// @param component the component type itself (not a subclass or an implementation of it)
    /// @throws NullPointerException if `component` is `null`
    /// @throws IllegalArgumentException if `component` is not a component type, if the handle is provisional, or if
    /// the entity is not alive
    /// @throws IllegalStateException if a tick is running
    /// @since 0.1.0
    void remove(long entity, Class<?> component);

    /// Tells whether an entity has a component.
    ///
    /// @param entity the entity's handle
    /// @param component the component type itself (not a subclass or an implementation of it)
    /// @return `true` if the entity is alive and has the component; `false` for a dead or stale handle
    /// @throws NullPointerException if `component` is `null`
    /// @throws IllegalArgumentException if `component` is not a component type, or if the handle is provisional
    /// @since 0.1.0
    boolean has(long entity, Class<?> component);

    /// Tells whether a handle denotes a live entity.
    ///
    /// @param entity the handle
    /// @return `true` if the entity was created and not destroyed since
    /// @throws IllegalArgumentException if the handle is provisional
    /// @since 0.1.0
    boolean isAlive(long entity);

    /// Returns the number of live entities.
    ///
    /// @return the number of live entities
    /// @since 0.1.0
    int entityCount();

    /// Returns a new detached value of a component, holding its default values.
    ///
    /// The value is an instance of the class the engine generated for the component, on storage of its own: what
    /// the component's constructor produces, zeros for an interface's accessors. Each call allocates, like `new`:
    /// call it at setup and reuse the value, for instance with [#add(long, Object)], which copies it.
    ///
    /// @param <C> the component type
    /// @param component the component type itself (not a subclass or an implementation of it)
    /// @return a new value of the component holding its defaults
    /// @throws NullPointerException if `component` is `null`
    /// @throws IllegalArgumentException if `component` is not a component type
    /// @since 0.1.0
    <C> C newValue(Class<C> component);

    /// Returns the world's store of a component, for typed access between ticks.
    ///
    /// The store reads, writes and changes the structure immediately, like the world's own calls, and skips their
    /// class lookups. Every call returns the same instance: obtain it once, at setup. It is usable between ticks
    /// only: every call on it throws [IllegalStateException] during a tick, where systems take stores as parameters
    /// instead.
    ///
    /// @param <C> the component type
    /// @param component the component type itself (not a subclass or an implementation of it)
    /// @return the component's store
    /// @throws NullPointerException if `component` is `null`
    /// @throws IllegalArgumentException if `component` is not a component type
    /// @throws IllegalStateException if a tick is running
    /// @since 0.1.0
    <C> Store<C> store(Class<C> component);

    /// Shrinks the capacity of every table to its number of entities, for instance after unloading a level.
    ///
    /// Tables are kept, even empty ones, so the systems' matches and the cached transitions stay. The arrays grow
    /// again by doubling when needed; the call allocates the shrunk arrays, so keep it off the hot path.
    ///
    /// @throws IllegalStateException if a tick is running
    /// @since 0.1.0
    void trim();
}
