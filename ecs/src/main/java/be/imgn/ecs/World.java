package be.imgn.ecs;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/// The entities and their components.
///
/// An entity is a `long` handle, never `0L`: a handle stays valid until the entity is destroyed, and a destroyed
/// entity's handle is never alive again, even once its slot is reused. A provisional handle from
/// [Commands#create()] (bit 63 set) is not an entity yet: every call taking a handle rejects it.
///
/// Calls between ticks take effect immediately. During a tick the world's structure is frozen: the structural calls
/// (`create`, `spawn`, `destroy`, both `add`s, `remove`, `store`, `trim`, and the snapshot calls but
/// `writeTemplate`) throw [IllegalStateException], as do `query`, `commands` and `template`, and systems record their
/// structural changes on [Commands] instead. Between ticks, an open [Cursor] freezes the structure too: `create`,
/// `spawn`, `destroy`, both `add`s, `remove`, `trim` and those snapshot calls throw, and changes are recorded in
/// [#commands()], applied when the last open cursor returns.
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
    /// again by doubling when needed; the call allocates the shrunk arrays, so keep it off the hot path. It also
    /// releases what snapshot loads keep for the next one: the spare entity records, the remap array and the string
    /// scratch buffer.
    ///
    /// @throws IllegalStateException if an observer is running, if a tick is running, or if a cursor opened between
    /// ticks is open
    /// @since 0.1.0
    void trim();

    /// Writes a snapshot of the world: the catalogue of its serialized components (binary names, serialized
    /// column names and kinds, enum constant names), its entity records (generations, free indices, retired
    /// indices) and its non-empty tables, column by column. Components marked `@Component(serialized = false)`
    /// and `transient` fields are left out; templates, provided values, activation flags, interval accumulators
    /// and change stamps are not part of a snapshot.
    ///
    /// The call allocates nothing once the world wrote its first snapshot.
    ///
    /// @param out the stream, written big-endian
    /// @throws IOException if the stream fails
    /// @throws NullPointerException if `out` is `null`
    /// @throws IllegalStateException if an observer is running, if a tick is running, or if a cursor opened
    /// between ticks is open
    /// @throws UnsupportedOperationException if a serialized component's descriptor has no codec
    /// @since 0.1.0
    void writeSnapshot(DataOutput out) throws IOException;

    /// Adds the entities of a snapshot to the world.
    ///
    /// Components are matched by binary name: one unknown to this world, or now `serialized = false`, is
    /// skipped. Columns are matched by name: a column the snapshot lacks, and every `transient` field, takes the
    /// default of the component (what its constructor produces); a column the component no longer has is
    /// skipped; a column whose kind changed loads only through a widening primitive conversion. Enum values are
    /// matched by constant name.
    ///
    /// Into an empty world (no live entity), the saved handles are restored as written, and later [#create()]
    /// calls return what they would have in the saved world: handles and templates holding entity references
    /// from before the load must not be used after it. Into a world that is not empty, each loaded entity gets a
    /// new handle, and every serialized [EntityRef] member is remapped to the new handle of the entity it named,
    /// or to `0L` if that entity was not loaded.
    ///
    /// Loaded rows of tracked components are stamped as added. The load is one round: after it commits, each
    /// loaded relationship links under its target, or follows its [OnTargetDestroyed] policy if the target is not
    /// alive, then `@OnCreate` and `@OnAdd` observers run before the call returns. If the load fails before it
    /// commits, the world is left exactly as it was, tables created by the load and grown capacities excepted.
    ///
    /// @param in the stream
    /// @throws SnapshotFormatException if the snapshot is malformed or cannot be loaded into this world
    /// @throws IOException if the stream fails or ends early
    /// @throws NullPointerException if `in` is `null`
    /// @throws IllegalStateException if an observer is running, if a tick is running, or if a cursor opened
    /// between ticks is open
    /// @since 0.1.0
    void readSnapshot(DataInput in) throws IOException;

    /// Writes a template, flattened, like a snapshot of one table without entities. A template is immutable, so
    /// this may be called at any time, during a tick, under a cursor or from an observer.
    ///
    /// @param template a template of this world
    /// @param out the stream
    /// @throws IOException if the stream fails
    /// @throws NullPointerException if `template` or `out` is `null`
    /// @throws IllegalArgumentException if another world built the template
    /// @since 0.1.0
    void writeTemplate(Template template, DataOutput out) throws IOException;

    /// Reads a template written by [#writeTemplate(Template, DataOutput)], under the matching rules of
    /// [#readSnapshot(DataInput)]. Entity references are read as written: templates holding them are read back
    /// only in the world that wrote them.
    ///
    /// @param in the stream
    /// @return the template
    /// @throws SnapshotFormatException if the template is malformed or cannot be loaded into this world
    /// @throws IOException if the stream fails or ends early
    /// @throws NullPointerException if `in` is `null`
    /// @throws IllegalArgumentException if a relationship's target is not alive in this world; no template is
    /// built
    /// @throws IllegalStateException if an observer is running, if a tick is running, or if a cursor opened
    /// between ticks is open
    /// @since 0.1.0
    Template readTemplate(DataInput in) throws IOException;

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
