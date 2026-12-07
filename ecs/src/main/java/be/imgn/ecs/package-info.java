/// The public API of imgn ecs: components, systems, the engine and the world.
///
/// ## Declaring systems
///
/// There is no `@System` annotation: the name would shadow `java.lang.System` in every class that imports it. A
/// system is a method annotated with exactly one of these three; the first two both mark the method as a system and
/// name its group, the set of systems that [Engine#systems(Class)] returns and [SystemGroup#tick(float)] runs:
///
/// - a *group annotation*: an annotation type marked [GroupingAnnotation], such as the shipped [Update] and
///   [Render], or one you declare yourself; the system runs in the group's main phase:
///
/// ```java
/// @GroupingAnnotation
/// @Target(ElementType.METHOD)
/// public @interface Movement {}
///
/// class Physics {
///     @Movement
///     void move(Position position, Velocity velocity, @Delta float delta) {
///         position.x(position.x() + velocity.x() * delta);
///     }
/// }
///
/// engine.systems(Movement.class).tick(delta);
/// ```
///
/// - a *phase annotation*: an annotation type marked [PhaseAnnotation], such as the shipped [PreUpdate] and
///   [PostUpdate], or one you declare yourself; the system belongs to the phase's group and runs in the phase's place
///   within the group's tick:
///
/// ```java
/// @PhaseAnnotation(group = Update.class, after = PostUpdate.class)
/// @Target(ElementType.METHOD)
/// public @interface LateUpdate {}
///
/// class Followers {
///     @LateUpdate
///     void follow(Follower follower, @Read Position position) { ... }
/// }
///
/// engine.systems(Update.class).tick(delta);   // PreUpdate, Update, PostUpdate, then LateUpdate
/// ```
///
/// - [Standalone]: the system belongs to no group, and runs only when its handle, from
///   [Engine#system(Class, String)], is ticked:
///
/// ```java
/// class Navigation {
///     @Standalone
///     void rebuildPaths(@Read Position position, @Read Obstacle obstacle) { ... }
/// }
///
/// engine.system(Navigation.class, "rebuildPaths").tick(delta);
/// ```
///
/// The guide explains the three ways in [Declaring systems](https://imgn.dev/ecs/systems.html#declaring-systems).
///
/// A system runs once per entity matching its aspect: every component parameter (except `@Nullable` ones), plus the
/// components of [With], [Without], [WithAny] and [AspectAnnotation] annotations on the method. A system with no
/// such requirement is a no-entity system: it runs once per tick of its group, and takes only [Delta], [World],
/// [Commands], [Store] and [Query] parameters. [Interval] runs a system at most once per interval.
///
/// A group's systems run in its defined order: phases in their order, [Before] and [After] constraints, then the
/// declaring class's binary name and the declaration order. [SystemHandle] and [HostHandle] activate and deactivate
/// systems, and tick one on its own. [Query] parameters and [World#query(Aspect)] iterate
/// other sets of entities.
///
/// ## Observers
///
/// An observer is a method of a host annotated [OnAdd], [OnRemove], [OnCreate] or [OnDestroy]: it runs for the
/// entities that gained or lost a component, or were created or destroyed. It takes the parameters of a system except
/// [Delta], and its component parameters and aspect annotations filter the entities. An observer is not a system: it
/// has no group, no handle and no [Interval], and is always active; a method name is unique among a host's systems
/// and observers alike.
///
/// ```java
/// class HealthRules {
///     @OnAdd
///     @With(Enemy.class)
///     void scale(Health health) { ... }              // enemies gaining Health; the value is written back
///
///     @OnRemove
///     void lost(@Read Health health, @EntityId long entity, World world) { ... }   // the value as it was
/// }
/// ```
///
/// Changes are applied in rounds: one buffer of a flush, or one structural [World] or [Store] call between ticks.
/// After each round, its observers run once per event, never once per entity: removals first, then destructions,
/// creations and additions, and the observers of one event in their host's binary name, then declaration order.
/// Between ticks, they run before the call returns; during a tick, at the flush. A removal observer sees the values
/// as they were before the change, captured by the engine; the others see the current values. An addition of a
/// component the entity holds already, and a value write, are no event.
///
/// An observer records structural changes through its own [Commands], applied as further rounds of the same flush or
/// call, pass after pass until none records anything (at most 1,000 passes). While an observer runs, structural
/// [World] and [Store] calls, [World#commands()], [World#query(Aspect)], [World#store(Class)], [World#trim()], ticks
/// and a handle's `activate` and `deactivate` throw [IllegalStateException]. An observer that throws stops the flush
/// or the call: what was applied stays applied, the rest is discarded, and the throwable propagates.
///
/// ## Relationships
///
/// A `long` member marked [EntityRef] holds an entity handle: a value recorded into [Commands] may name an entity
/// created by the same flush, through its provisional handle, which the flush replaces by the real one. A component
/// marked [Relation] is a relationship: its one reference, a field, is its target, and the engine keeps the reverse
/// index from each target to its sources, walked through [RelationStore]. When a target is destroyed, each source
/// follows the relationship's [OnTargetDestroyed] policy. The engine ships one relationship, [ChildOf]:
///
/// ```java
/// var childOf = new ChildOf();
/// childOf.parent = parent;
/// world.add(child, childOf);                     // linked under parent
/// var children = world.relationStore(ChildOf.class);
/// for (long c = children.firstSource(parent); c != 0L; c = children.nextSource(c)) { ... }
/// world.destroy(parent);                         // destroys the child too
/// ```
///
/// ## Templates
///
/// A [Template] is an immutable set of component values, built once at setup and spawned many times: each spawn
/// creates the entity straight in its table, with one cell copy per column from the template's row. Per-spawn values
/// are added after the spawn, which overwrites them in place, without a row move when recorded in the same buffer:
///
/// ```java
/// var goblin = world.template()
///         .with(world.newValue(Position.class))
///         .with(health)
///         .tag(Enemy.class)
///         .build();
/// long entity = commands.spawn(goblin);          // during a tick; world.spawn(goblin) between ticks
/// positions.add(commands, entity, position);     // the per-spawn value, overwritten in place
/// ```
///
/// ## Snapshots
///
/// Between ticks, [World#writeSnapshot(java.io.DataOutput)] writes the world's serialized components, entity records
/// and tables column by column, and [World#readSnapshot(java.io.DataInput)] adds a snapshot's entities to a world:
/// into an empty world with their saved handles, into another with new handles and entity references remapped.
/// Components and columns are matched by name, so a component may gain, lose or widen columns between versions.
/// `@Component(serialized = false)` components and `transient` fields are not written; after a load they hold their
/// defaults, and an `@Added` system restores them:
///
/// ```java
/// try (var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(path)))) {
///     world.writeSnapshot(out);
/// }
/// ```
///
/// Templates are written and read the same way, with [World#writeTemplate(Template, java.io.DataOutput)] and
/// [World#readTemplate(java.io.DataInput)].
///
/// ## Parallelism
///
/// By default every system runs on the thread that ticks. Providing a `ThreadFactory` switches parallelism on, and
/// accepts its contract:
///
/// ```java
/// var threads = Thread.ofPlatform().name("ecs-worker-", 0).daemon(true).factory();
/// var injector = Injector.builder()
///         .bind(EngineConfig.class, EngineConfig.defaults().workers(threads))
///         .build();
/// ```
///
/// - **Groups.** A group runs its systems on the workers and the thread that ticks, unless its annotation is
///   declared `@GroupingAnnotation(parallel = false)`, as [Render] is; [EngineConfig#parallel(Class, boolean)]
///   overrides the declaration. Systems still run in their defined order wherever they conflict.
/// - **Access.** Two systems conflict when they share a host, when either is a no-entity system that does not
///   declare its access, or when one writes what the other reads or writes: a component parameter, `Store<C>` or
///   `RelationStore<C>` writes its component unless `@Read`; aspect, change-filter and `Query` components are read;
///   provided values are written by their provider and read by their consumers. State the engine cannot see is
///   declared with [Reads] and [Writes]; undeclared shared state, or a store or `Commands` kept in a host field and
///   used by another system, is a data race the engine cannot catch.
/// - **Splitting a system.** A [Parallel] per-entity system splits its rows into chunks across the participants, in
///   any group and in its own tick; each chunk records into a buffer of its own, applied in chunk order.
/// - **Failures.** A throwable on a worker stops the tick from starting more systems, and is rethrown on the thread
///   that ticks, the others suppressed; the commands recorded since the last flush are discarded.
/// - **Lifecycle.** The workers start when the engine is built and stop on [Engine#close()], which closing the
///   injector calls.
///
/// ## Composing an engine
///
/// An engine holds the systems and observers of every host whose contribution is on the path. Four ways shape it:
///
/// - **Conditions.** A host's inject conditioning annotations, such as `@ConditionalOnProperty`, are copied onto its
///   contribution, so a host a condition excludes takes its systems and observers with it. Loop code tests an
///   optional feature with [Engine#hasSystem(Class, String)].
/// - **Filters.** [EngineConfig#hostFilter(java.util.function.Predicate)] and
///   [EngineConfig#groupFilter(java.util.function.Predicate)] build only the members of the hosts, and the systems of
///   the groups, they accept; a system in a phase is filtered by its group, a standalone system and an observer by
///   their host only. A host none of whose members is built is never created, but its dependencies must still be
///   bound.
/// - **Required groups.** [EngineConfig#requireGroups(java.util.Set)] makes engine build fail when a group ends up
///   with no system built, telling a missing module or a filtered group from one meant to be empty.
/// - **Several engines.** Each injector holds one world and one engine, sharing no mutable state with the others:
///   several engines tick in one process, each from its own loop thread.
///
/// Components and systems may live in separately compiled modules. Every system and observer records the layout of
/// each component it was compiled against, and engine build compares it with the component on the path before any
/// generated class is instantiated:
///
/// ```
/// game.physics.Movement.move (module game.physics) was compiled against component game.core.Position with layout
/// 0x3c1f6a2be8d0947f, but game.core.Position on the path has layout 0x9a07b1c2d3e4f506: recompile game.physics
/// ```
///
/// On the module path, a module that exports a package holding components or hosts declares
/// `requires transitive be.imgn.ecs`: the public classes generated beside them use `ecs`'s and inject's types,
/// which javac's `exports` lint, an error under `-Werror`, requires the module to re-export. A module that
/// keeps such packages unexported, or opened only, needs no `transitive`.
@NullMarked
package be.imgn.ecs;

import org.jspecify.annotations.NullMarked;
