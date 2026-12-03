package be.imgn.ecs;

/// The entities and their components.
///
/// An entity is a `long` handle, never `0L`: a handle stays valid until the entity is destroyed, and a destroyed
/// entity's handle is never alive again, even once its slot is reused. Calls between ticks take effect immediately.
/// Structural calls (`create`, `destroy`, `add`, `remove`) from a running system are unsupported in this version.
///
/// @since 0.1.0
public interface World {

    /// Creates an entity without components.
    ///
    /// @return the new entity's handle
    /// @since 0.1.0
    long create();

    /// Destroys an entity and its components; its handle is never alive again.
    ///
    /// @param entity the entity's handle
    /// @throws IllegalArgumentException if the entity is not alive
    /// @since 0.1.0
    void destroy(long entity);

    /// Adds a component to an entity, copying the value's stored members into the entity's row.
    ///
    /// The value may be any instance of a component type: a value from [#newValue(Class)], an instance of a
    /// component class or of its subclass, or the user's own implementation of a component interface. Its class is
    /// resolved to its component type once per class, through a `ClassValue`. The copy is shallow (references are
    /// copied, not the objects they point to), and the value is not kept. If reading the value throws (a getter of
    /// the user's own implementation), the exception propagates and the entity is left as it was.
    ///
    /// @param entity the entity's handle
    /// @param component the component value to copy
    /// @throws NullPointerException if `component` is `null`
    /// @throws IllegalArgumentException if the value's class is not a component, or is two components at once, if
    /// the entity is not alive, or if it already has that component
    /// @since 0.1.0
    void add(long entity, Object component);

    /// Removes a component from an entity; nothing happens if the entity does not have it.
    ///
    /// @param entity the entity's handle
    /// @param component the component type itself (not a subclass or an implementation of it)
    /// @throws NullPointerException if `component` is `null`
    /// @throws IllegalArgumentException if `component` is not a component type, or if the entity is not alive
    /// @since 0.1.0
    void remove(long entity, Class<?> component);

    /// Tells whether an entity has a component.
    ///
    /// @param entity the entity's handle
    /// @param component the component type itself (not a subclass or an implementation of it)
    /// @return `true` if the entity is alive and has the component; `false` for a dead or stale handle
    /// @throws NullPointerException if `component` is `null`
    /// @throws IllegalArgumentException if `component` is not a component type
    /// @since 0.1.0
    boolean has(long entity, Class<?> component);

    /// Tells whether a handle denotes a live entity.
    ///
    /// @param entity the handle
    /// @return `true` if the entity was created and not destroyed since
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
}
