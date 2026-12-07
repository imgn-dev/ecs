package be.imgn.ecs;

/// The entities and their components.
///
/// An entity is a `long` handle, never `0L`: a handle stays valid until the entity is destroyed, and a destroyed
/// entity's handle is never alive again, even once its slot is reused. A provisional handle from
/// [Commands#create()] (bit 63 set) is not an entity yet: every call taking a handle rejects it.
///
/// Calls between ticks take effect immediately. During a tick the world's structure is frozen: the structural calls
/// (`create`, `spawn`, `destroy`, both `add`s, `remove`, `store` and `trim`) throw [IllegalStateException], as do
/// `query`, `commands` and `template`, and systems record their structural changes on [Commands] instead. Between
/// ticks, an open [Cursor] freezes the structure too: `create`, `spawn`, `destroy`, both `add`s, `remove` and `trim`
/// throw, and changes are recorded in [#commands()], applied when the last open cursor returns.
///
/// @since 0.1.0
public interface World {

    /// Creates an entity without components.
    ///
    /// @return the new entity's handle
    /// @throws IllegalStateException if an observer is running, if a tick is running, or if a cursor opened between
    /// ticks is open
    /// @since 0.1.0
    long create();

    /// Destroys an entity and its components; its handle is never alive again.
    ///
    /// @param entity the entity's handle
    /// @throws IllegalArgumentException if the handle is provisional, or if the entity is not alive
    /// @throws IllegalStateException if an observer is running, if a tick is running, or if a cursor opened between
    /// ticks is open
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
    /// @throws IllegalStateException if an observer is running, if a tick is running, or if a cursor opened between
    /// ticks is open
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
    /// @throws IllegalStateException if an observer is running, if a tick is running, or if a cursor opened between
    /// ticks is open
    /// @since 0.1.0
    void add(long entity, Class<?> component);

    /// Removes a component from an entity; nothing happens if the entity does not have it.
    ///
    /// @param entity the entity's handle
    /// @param component the component type itself (not a subclass or an implementation of it)
    /// @throws NullPointerException if `component` is `null`
    /// @throws IllegalArgumentException if `component` is not a component type, if the handle is provisional, or if
    /// the entity is not alive
    /// @throws IllegalStateException if an observer is running, if a tick is running, or if a cursor opened between
    /// ticks is open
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
    /// @throws IllegalStateException if an observer is running, or if a tick is running
    /// @since 0.1.0
    <C> Store<C> store(Class<C> component);

    /// Returns the world's store of a [Relation] component as a [RelationStore], to walk its reverse index between
    /// ticks.
    ///
    /// It is the instance [#store(Class)] returns, with the same rules: obtain it once, at setup, and use
    /// it between ticks only.
    ///
    /// @param <C> the relationship component type
    /// @param relationship the relationship component type itself (not a subclass of it)
    /// @return the component's store
    /// @throws NullPointerException if `relationship` is `null`
    /// @throws IllegalArgumentException if `relationship` is not a component type, or not a relationship
    /// @throws IllegalStateException if an observer is running, or if a tick is running
    /// @since 0.1.0
    <C> RelationStore<C> relationStore(Class<C> relationship);

    /// Returns a new builder of a [Template], to build at setup: in a host's `@Inject` constructor before engine
    /// build, or between ticks.
    ///
    /// @return a new builder
    /// @throws IllegalStateException if an observer is running, or if a tick is running
    /// @since 0.1.0
    Template.Builder template();

    /// Spawns an entity of a template: the entity is created straight in the template's table, its row a copy of
    /// the template's values, with no transition lookup and no allocation.
    ///
    /// The spawn is a round of its own: `@OnCreate`, then the `@OnAdd` observers of each component, run with the
    /// template's values before the call returns; every tracked component is stamped as added. A per-spawn value
    /// added to the entity afterwards overwrites in place, stamps a change and fires no event. Each relationship of
    /// the template links the entity under its target, which is checked first.
    ///
    /// @param template a template of this world
    /// @return the new entity's handle
    /// @throws IllegalStateException if an observer is running, if a tick is running, or if a cursor opened between
    /// ticks is open
    /// @throws NullPointerException if `template` is `null`
    /// @throws IllegalArgumentException if another world built the template, or if the target of one of its
    /// relationships is no longer alive; nothing changes then
    /// @since 0.1.0
    long spawn(Template template);

    /// Shrinks the capacity of every table to its number of entities, for instance after unloading a level.
    ///
    /// Tables are kept, even empty ones, so the systems' matches and the cached transitions stay. The arrays grow
    /// again by doubling when needed; the call allocates the shrunk arrays, so keep it off the hot path.
    ///
    /// @throws IllegalStateException if an observer is running, if a tick is running, or if a cursor opened between
    /// ticks is open
    /// @since 0.1.0
    void trim();

    /// Builds a query of the entities matching an aspect, for code between ticks.
    ///
    /// Each call builds and registers a new query, kept for the world's lifetime: every table created later is
    /// tested against it once. Building a query is setup: build it once and reuse it. The query is usable between
    /// ticks only; systems take queries as parameters instead.
    ///
    /// A query with change filters ([Aspect#changed(Class...)], [Aspect#added(Class...)]) tracks their components
    /// from now on and keeps its last start, the counter value its build took. Opening a cursor while none of its
    /// cursors is open starts a pass, which sees the changes made since the previous pass (or the build), each
    /// once; a change made during a pass is seen by the next one. Outside a pass, `count` and `contains` answer
    /// what a pass started now would see.
    ///
    /// @param aspect the aspect
    /// @return a new query
    /// @throws NullPointerException if `aspect` is `null`
    /// @throws IllegalArgumentException if a class of the aspect is not a component type itself, if the aspect
    /// has no requirement (no required component, no alternatives and no change filter: it would match every
    /// entity), if it can never match (a component both required and excluded, every alternative excluded, or a
    /// filtered component excluded), or if a tag is in a `changed` group
    /// @throws IllegalStateException if an observer is running, or if a tick is running
    /// @since 0.1.0
    Query query(Aspect aspect);

    /// Returns the world's buffer of structural changes, for code iterating a cursor between ticks.
    ///
    /// While a cursor opened between ticks is open, the structure is frozen, and changes are recorded here instead,
    /// through [Commands] and the recording calls of the world's stores: `frozen.remove(world.commands(), entity)`.
    /// They are applied in record order when the last open cursor returns. Recording while no cursor is open throws
    /// [IllegalStateException]. Every call returns the same instance.
    ///
    /// @return the world's buffer
    /// @throws IllegalStateException if an observer is running, or if a tick is running
    /// @since 0.1.0
    Commands commands();
}
