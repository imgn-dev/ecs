# Milestone 13: Modularity and testing support

## Scope

- **Layout hashes across separately compiled modules**: each component descriptor exposes a hash of its published
  layout (Milestone 1's `LAYOUT` constant: per column in layout order, its shape, member name, kind, `@EntityRef` flag
  and type, plus the relation flag); each contribution records, for every system and observer, the hashes of the
  components it was compiled against; engine build compares them before any generated system or observer is
  instantiated, and fails with a clear message when they differ or when a component has no descriptor on the path
  (vision §7.18 "Separate compilation").
- **Module path**: the `ecs` runtime and user applications run as named JPMS modules, without reflection or opened
  packages: members generated code cannot reach directly are reached through `VarHandle`s that `$C$$Impl` obtains
  with `MethodHandles.privateLookupIn` in the component's own module, which needs no `opens` (a stored member
  inherited from a supertype in another module is a compile error, Milestone 1); factories registered with inject's
  `register-factories` goal or by hand (vision §7.18 "Module path", §5).
- **Conditions copied onto contributions**: the host's conditioning annotations are copied onto `$Host$$Systems`, so a
  host excluded by an inject condition takes its systems and observers with it (vision §4.1 "Contribution", §7.18
  "Composing an engine").
- **`EngineConfig` filters by group or host**: systems of excluded groups or hosts, and observers of excluded hosts,
  are not built; a phase system is filtered by its group; standalone systems are filtered by host only (vision §7.18,
  §7.1; [standalone-systems](../decisions/standalone-systems.md)).
- **Required groups**: `EngineConfig.requireGroups(Set<Class<? extends Annotation>>)` makes engine build fail when a
  named group ends up with no built system (its phases' systems count), which tells an excluded or wrong group from
  an intentionally empty one (vision §7.1).
- **Several engines**: one injector per engine, several in one process, ticked from different loop threads, sharing
  no mutable state (vision §7.18 "Several engines").
- **`hasSystem` with conditional hosts**: Milestone 5's `engine.hasSystem(host, method)` tested against hosts that an
  inject condition or a filter removes, the pattern loop code uses for an optional feature (vision §7.18, §7.1).
- **`ecs-testing`**: a test engine builder over `Injector.builder()` and AssertJ assertions on worlds and entities
  (vision §5, §7.17).

## Non-goals

- Component ids fixed at compile time or persisted across runs: ids stay assigned when the `World` is built (vision
  §7.18); snapshots use names (Milestone 12).
- Keeping a filtered host's dependencies out of the bindings: a host whose members are all excluded by `EngineConfig`
  filters (or `TestEngine.Builder.hosts`) is never created, since its contribution takes a `Provider` of it (vision
  §4.1), but inject checks every binding when the injector is created, so the host's dependencies must still be
  bound; conditions remove the host and its contribution from the graph.
- Per-injector condition properties (see Prerequisites).
- Hot-reloading modules, or adding and removing modules after engine build.
- Testing helpers for processors (gaia-processing-testing covers them) and allocation assertions in `ecs-testing`.

## Modules

- **`ecs-processor`**: computes the layout hash of every component (64-bit FNV-1a over the UTF-8 bytes of a canonical
  string: a first line `relation` or `component`, then Milestone 1's `LAYOUT` constant, one line per column in layout
  order with its shape, field or accessor name, kind, `@EntityRef` flag and type; a tag's layout is empty) and emits it
  as the descriptor's `LAYOUT_HASH` constant; gives every contribution the host's class literal, its members'
  `SystemInfo` and `ObserverInfo` as `members()` (each `SystemInfo` with its group's class literal, for a phase system
  the group its `@PhaseAnnotation` names), and one `LayoutUse` per (member, component) pair, reading `LAYOUT_HASH` from
  descriptors compiled earlier (`VariableElement.getConstantValue()`) and computing it for components of the same
  compilation; guards each member's instantiation in the factory method with `context.builds(info)`, passing that
  member's own `SystemInfo` or `ObserverInfo`, and calls the host provider's `get()` only when the first member passes,
  once per contribution (systems and observers share the instance); copies every host annotation meta-annotated
  `@ConditioningAnnotation` (by qualified name) onto the contribution with gaia's `Annotation.of(AnnotationMirror)`.
  Generated classes declare no static field other than `static final` constants of immutable values: primitives,
  `String`, `$C$$Impl`'s `VarHandle`s (component-shapes) and Milestone 12's `List<SerializedField>` built with
  `List.of`.
- **`ecs`**: the SPI additions below; at engine build, filters and the layout check before any member is instantiated,
  then `requireGroups`; `EngineConfig.hostFilter`, `groupFilter`, `requireGroups`; the module descriptor (below). The
  factory registration chosen in Milestone 1 (`register-factories` or by hand) is kept; this milestone verifies it on
  the module path.
- **`ecs-testing`**: `TestEngine`, `EcsAssertions`, `WorldAssert`, `EntityAssert`; module `be.imgn.ecs.testing`.
- **`ecs-tests`**: separate-compilation, module-path, condition, filter and several-engine tests, and the tests of
  `ecs-testing` (which need user code compiled through both processors, already configured here); reuses Milestone
  12's isolated-compilation harness.
- **`ecs-benchmarks`**: `SeveralEnginesBenchmark`.
- POMs: `ecs` and `assertj-core` (compile scope, version from the parent's AssertJ BOM) in `ecs-testing`;
  `ecs-testing` (test scope) in `ecs-tests`; `archunit-junit6` (managed by the parent) as a test dependency of `ecs`.

Module descriptors:

```java
module be.imgn.ecs {
    requires transitive be.imgn.inject;          // generated contributions and factories in user modules use it
    requires be.imgn.gaia.core;
    requires static transitive org.jspecify;
    exports be.imgn.ecs;
    exports be.imgn.ecs.spi;
    // World, Engine, default bindings, the shipped phase descriptors (Milestone 4), ChildOf's descriptor:
    provides be.imgn.inject.context.Factory with ...;
}

module be.imgn.ecs.testing {
    requires transitive be.imgn.ecs;
    requires transitive org.assertj.core;
    exports be.imgn.ecs.testing;
}
```

## API sketch

```java
package be.imgn.ecs;

public final class EngineConfig {                 // Milestones 1 and 11, plus; each returns a changed copy, read by the
                                                  // engine through ApiAccess (no public getters)
    // A system is built if its host passes the host filter and, unless standalone, its group (for a phase system,
    // the phase's group) passes the group filter. Observers are built if their host passes the host filter. Both
    // accept everything by default; each call is ANDed with the filter already set, so an application's filter and
    // one added by a test both apply.
    public EngineConfig hostFilter(Predicate<? super Class<?>> hosts);
    public EngineConfig groupFilter(Predicate<? super Class<? extends Annotation>> groups);
    // Adds groups that must have at least one built system (in the group or its phases, active or not), else engine
    // build fails naming them. IAE for Standalone.class; a phase annotation fails engine build, naming its group.
    public EngineConfig requireGroups(Set<Class<? extends Annotation>> groups);
}
```

Sets instead of varargs: `Class<? extends Annotation>` is not reifiable, so a varargs parameter would warn at the
declaration and every call site under the parent's `-Xlint:all -Werror`.

SPI additions (`be.imgn.ecs.spi`):

```java
public abstract class ComponentDescriptor {      // Milestones 1, 9 and 12, plus:
    public abstract long layoutHash();            // generated: returns LAYOUT_HASH
    // its @EntityRef flags are those entityRef(column) reports (Milestone 9)
}

public final class SystemInfo {                  // Milestones 1 to 11, plus (a copy, as withAspect and withPhase:
                                                  // the constructor is at Checkstyle's 7-parameter limit):
    public SystemInfo withGroupType(Class<? extends Annotation> groupType);   // NPE; IAE unless its binary name
                                                  // is group(); ISE for a standalone system
    public @Nullable Class<? extends Annotation> groupType();  // the group's class literal (a phase system: the
}                                                 // group its phase names); null for a standalone system
public record LayoutUse(String method, String component, long layoutHash) {}   // binary name, hash compiled against

public abstract class SystemContribution {       // Milestones 1, 6 and 8, plus (all read before any create):
    public abstract Class<?> hostType();
    public abstract List<MemberInfo> members();   // every SystemInfo and ObserverInfo, declaration order
    public abstract List<LayoutUse> layouts();
}

public interface EngineContext {                 // plus:
    boolean builds(MemberInfo member);            // false for a member excluded by a filter: not instantiated
}
```

`members()` returns the very `SystemInfo` and `ObserverInfo` instances (Milestone 1's `MemberInfo` and its two
subclasses) that `create` and `observers` later pass to the generated classes: the contribution builds them in its
constructor. The group filter reads `groupType()` of each `SystemInfo`; an `ObserverInfo` has no group and passes
the host filter only. `builds` takes one of these instances, as `commands(MemberInfo)` and `query(MemberInfo, ...)`
do: the context is engine-wide, and two hosts may each have a `move`. A `LayoutUse` is read from its own
contribution, and method names are unique across a class's systems and observers (Milestone 8), so it identifies a
member by its method name alone. Vision §7.18 has each generated system and observer class carry the hashes it was
compiled against; this milestone reads that as constants of the contribution, the generated class that creates them,
because engine build must read them before any system or observer class is instantiated.

Engine build, per contribution: the host filter on `hostType()` (an excluded host's contribution is never asked to
create anything, and its value uses are ignored); Milestone 4's phase checks (a phase with no descriptor, a recorded
group that differs from the phase descriptor's) over every system of an included host, so the group filter never
decides on a stale `groupType()`; the group filter on each grouped member; for each built member, its
`LayoutUse`s against the `World`'s descriptors by binary name: a missing descriptor or a different hash fails engine
build before any generated class is instantiated, so a removed or changed component never surfaces as a
`NoClassDefFoundError` from `$C$$Impl`'s initializer or a `NoSuchMethodError` from a stale call to one of its
generated members (`$attach`, `$row`, `$load`, `$store`, `$copyIn`). Members excluded by a filter are not checked:
they never load. Then Milestone 4's ordering checks (which see every system of an included host, as Milestone 5's
standalone systems are seen, while only built systems become nodes; a target on an excluded host counts as absent)
and Milestone 6's value checks over the built members, the factory methods, and finally `requireGroups`. The message
names the host and method, the component, both hashes, and
where the stale code comes from: the host's module when it is named, otherwise its code source location.

```java
package be.imgn.ecs.testing;

public final class TestEngine implements AutoCloseable {
    public static Builder builder();
    public Engine engine();
    public World world();
    public Injector injector();
    public void tick(Class<? extends Annotation> group, float delta);    // engine.systems(group).tick(delta)
    @Override public void close();                                       // closes the injector, stopping workers

    // Over Injector.builder(). hosts and groups filter which systems are built; a host with no member built is
    // never created, but its dependencies must still be bound (see Non-goals).
    public static final class Builder {
        public <T> Builder bind(Class<T> type, T instance);              // IAE for EngineConfig.class: use config
        public Builder config(EngineConfig config);                      // default: EngineConfig.defaults()
        public Builder hosts(Class<?>... hosts);                         // ANDed with config's host filter
        public Builder groups(Set<Class<? extends Annotation>> groups);  // ANDed with config's group filter
        public TestEngine build();
    }
}

public final class EcsAssertions {
    public static WorldAssert assertThat(TestEngine test);             // asserts on test.world()
}

public final class WorldAssert extends AbstractAssert<WorldAssert, World> {
    public WorldAssert hasEntityCount(int expected);
    public WorldAssert hasNoEntities();
    public WorldAssert hasEntitiesMatching(Aspect aspect, int expected);  // a cached query's count()
    public EntityAssert entity(long entity);
}

public final class EntityAssert extends AbstractAssert<EntityAssert, Long> {
    public EntityAssert isAlive();
    public EntityAssert isDestroyed();
    public EntityAssert has(Class<?>... components);                       // tags included
    public EntityAssert doesNotHave(Class<?>... components);
    // Reads the entity's C into world.newValue(type) through world.store(type) and asserts on that detached value,
    // in either component shape. Fails when the entity is dead or lacks C; IAE for a tag (use has).
    public <C> ObjectAssert<C> component(Class<C> type);
}
```

`hasEntitiesMatching` takes its query from a cache owned by the `TestEngine`, one `Query` per aspect (a map keyed by
`Aspect` equality), dropped with the engine: each `world.query(aspect)` builds and registers a query that lives as
long as the world (Milestone 3), so building one per assertion would grow the world's matching work and memory with
every assertion. Keying by aspect rather than by call site lets inline `Aspect.with(...)` arguments share one query.
The assertions therefore start from the `TestEngine`, not from a bare `World`: a static cache keyed by world would
be shared mutable state, and its queries would keep their worlds reachable. Template tables are not in the world's
table list (Milestone 10), so `WorldAssert` expects none: template rows count toward no assertion.

### As built

- **Zero-allocation test:** its two engines come from the module's own compilation, not from separately compiled
  modules: engines in separate class loaders could only be driven through reflection, which allocates. Separate
  compilation is covered by `SeparateCompilationTest` and `ModulePathTest`, and each engine still ticks on its own
  loop thread with its own recorded workers.
- **Group types:** a system whose group is not accessible from its host's package or module (a package-private group
  whose public phase the host uses) records its group type with `SystemInfo.withGroupTypeFrom(ClassLoader)`, which
  loads the group by name; every other grouped system keeps `withGroupType(G.class)`. So this milestone adds no
  compile error.
- **Layout hash of an older component:** a component compiled before this milestone has no `layoutHash()`; engine
  build fails with an `IllegalStateException` naming the component and where to recompile it, never an
  `AbstractMethodError`.
- **No legacy contributions:** `layoutHash()`, `hostType()`, `members()` and `layouts()` are abstract, so every
  contribution is filtered, listed and checked before any member is created; the order and the required groups are
  computed before creation too.
- **Required groups** are checked before any member is created, as soon as the built systems are known.
- **`SeveralEnginesTest`** ticks a `@Parallel` system over 4,096 rows, so both engines' workers run chunks.
- **Benchmarks:** 4 of 4 gates met, the two-thread library / baseline ratios at thresholds set from the
  measurement; two engines scale exactly as their baselines, and building 100 hosts of 3 systems takes about 93 ms
  ([results](../benchmarks/milestone-11-13.md), [report](../benchmarks/milestone-13-report.md)). The decisions are
  in [engine-composition](../decisions/engine-composition.md).

## Usage examples

Components and systems in separate Maven and JPMS modules:

```java
// module game.core
@Component
public interface Position { float x(); void x(float x); float y(); void y(float y); }   // the vision's accessors

// module game.physics, compiled against game.core
public final class Movement {
    @Update
    void move(Position position, @Read Velocity velocity, @Delta float delta) { ... }
}
```

```java
module game.physics {
    requires transitive be.imgn.ecs;             // reads be.imgn.inject transitively; transitive because the
                                                 // exported package's generated public classes use ecs and inject
                                                 // types (javac's exports lint)
    requires game.core;
    exports game.physics;
    // provides be.imgn.inject.context.Factory with ...: added by inject-maven-plugin's register-factories goal
}
```

If `game.core` gains a member in `Position` (or turns an accessor pair into a field, or renames one) and
`game.physics` is not recompiled, engine build fails:

```
Movement.move (module game.physics) was compiled against component game.core.Position with layout 0x3c1f…,
but game.core.Position on the path has layout 0x9a07…: recompile game.physics
```

On the class path, `(module game.physics)` becomes the code source, such as `(file:/…/game-physics.jar)`.

A feature excluded by an inject condition, its systems going with the host, and loop code that ticks its standalone
system only when present:

```java
@ConditionalOnProperty(value = "game.debug", havingValue = "true")
public final class DebugOverlay {
    @Render
    void drawBounds(@Read Position position, @Read Hitbox hitbox) { ... }

    @Standalone
    void draw() { ... }                           // Milestone 5's standalone system
}

// setup
@Nullable SystemHandle<DebugOverlay> overlay = engine.hasSystem(DebugOverlay.class, "draw")
        ? engine.system(DebugOverlay.class, "draw")
        : null;
// loop
if (overlay != null) {
    overlay.tick(delta);
}
```

A headless server excluding the render group and a host, and a client requiring its groups:

```java
var server = EngineConfig.defaults()
        .groupFilter(group -> group != Render.class)        // Render and all its phases (@PreRender providers too)
        .hostFilter(host -> host != CameraFollow.class);   // its @Update system only feeds rendering
var client = EngineConfig.defaults()
        .requireGroups(Set.of(Update.class, Render.class)); // fails engine build if a module is missing
```

Several engines in one process, one injector each:

```java
var rooms = new ArrayList<Injector>();
for (int i = 0; i < roomCount; i++) {
    var injector = Injector.create();                // one World and one Engine per injector
    rooms.add(injector);
    var engine = injector.getInstance(Engine.class);
    Thread.ofPlatform().name("room-" + i).start(() -> runRoom(engine));   // each engine has its own loop thread
}
// at shutdown, once the room loops have returned: rooms.forEach(Injector::close);
```

Testing a host with `ecs-testing`. `hosts(Movement.class)` builds and creates only `Movement`, but inject checks every
binding when the injector is created, so the dependencies of every host on the test path must be bound (here only
`PhysicsSettings`, in a test module holding few hosts):

```java
@Test
void moveAppliesVelocity() {
    try (var test = TestEngine.builder()
            .bind(PhysicsSettings.class, new PhysicsSettings(1f))
            .hosts(Movement.class)
            .build()) {
        var world = test.world();
        long entity = world.create();
        world.add(entity, world.newValue(Position.class));
        var velocity = world.newValue(Velocity.class);
        velocity.dx(2);
        world.add(entity, velocity);

        test.tick(Update.class, 0.5f);

        assertThat(test).entity(entity).isAlive().has(Position.class, Velocity.class)
                .component(Position.class).extracting(Position::x).isEqualTo(1f);
        assertThat(test).hasEntitiesMatching(Aspect.with(Position.class).without(Frozen.class), 1);
    }
}
```

## Dependencies

- **Milestone 1**: descriptors, contributions, `EngineContext`, `EngineConfig`, the `World`/`Engine` beans, the `ecs`
  module and its factory registration, the JMH harness and `ZeroAllocationTest`.
- **Milestone 2**: `world.store(...)` and `Store.read` between ticks, tags (assertions); `Store` uses recorded.
- **Milestone 3**: `world.query(Aspect)` and `count()` (assertions), aspects and `Query` uses recorded.
- **Milestone 4**: groups, phases and their groups, ordering constraints by binary name (absent targets without
  effect), `engine.systems` rejecting phases and `Standalone`.
- **Milestone 5**: `engine.hasSystem`, `engine.system`, standalone systems.
- **Milestone 6**: value descriptors, `SystemContribution.values()`, the provider checks that filters and conditions
  can trigger.
- **Milestone 7**: `@Changed`/`@Added` uses recorded.
- **Milestone 8**: observers and their `ObserverInfo`, filtered by host and carrying recorded hashes; their creation
  in the factory method; method names unique across a class's systems and observers.
- **Milestone 9**: `RelationStore<C>` uses recorded, the relation flag in the hash.
- **Milestone 11**: worker threads (several engines each with workers; `TestEngine.close()` stops them).
- **Milestone 12**: the isolated-compilation harness of `ecs-tests` (`IsolatedFixture`'s isolated mode), and the
  `List<SerializedField>` constant its descriptors declare (the static-field rule allows it).

Milestone 10 adds no system or observer code, so nothing here requires it.

## Prerequisites from gaia and inject

Relied on, present in the published versions: inject 0.2.0 `@ConditioningAnnotation`, `@ConditionalOnProperty`,
condition evaluation on generated factories, `Injector.create()`, `Injector.builder().bind(...)` overrides,
`Injector.close()` running `@PreDestroy`, the `be.imgn.inject` module (`exports be.imgn.inject.context`,
`uses Factory`), `inject-maven-plugin` 0.2.0 `register-factories` (patches or generates the module descriptor in
`process-classes`); gaia-core 0.2.0's module `be.imgn.gaia.core` (requires `org.jspecify` and
`com.google.errorprone.annotations` transitively); gaia-processing 0.2.0 `Annotation.of(AnnotationMirror)` for
copying annotations; gaia-processing-testing 0.2.0 `TestCompiler` and `Compilation.generatedFiles()` (class files
included) for compiling modules in sequence.

**Missing: per-injector condition properties.** In inject 0.2.0, and still on inject's main (0.2.1-SNAPSHOT, checked
2026-12-07), conditions read only `System.getProperty` (`DefaultContext.systemProperties()`); the constructor taking a
property map is package-private and `Injector.Builder` offers no property. Two engines in one JVM composed by
`@ConditionalOnProperty` (a client and a server) cannot differ, and tests that vary properties race when run
concurrently.

- *Proposed API*: `Injector.Builder.property(String name, String value)` and `properties(Map<String, String>)`,
  consulted by the `ConditionContext` before system properties; `TestEngine.Builder.property(...)` would delegate
  to it.
- *Workaround inside ecs* (this milestone uses it): compose engines that differ within one JVM with `EngineConfig`
  filters (filtered hosts are not created, but their dependencies must be bound; see Non-goals); condition tests load
  their fixtures through their own class loaders and hold JUnit's `@ResourceLock(Resources.SYSTEM_PROPERTIES)` while
  they set and restore properties.

## Test requirements

**Processor tests** (gaia-processing-testing): `LAYOUT_HASH` equal for identical layouts in different compilations
and different for each single change (field or accessor pair added, removed, renamed, reordered in the layout, that
is a member moved to a supertype, retyped, a field turned into an accessor pair or back, `@EntityRef` toggled on a
field or a getter, tag to data, `@Relation` toggled; declaration order inside one type is no change, since the
layout sorts members by type then name); contributions list every member's `SystemInfo` or `ObserverInfo`, each `SystemInfo` with its `groupType()`
(a phase system with the phase's group, `null` for a standalone system) and one `LayoutUse` per component a member
uses (parameters, `@Nullable`, aspects, `Store`, `RelationStore`, `Query`, `@Changed`/`@Added`, observed components);
a component from an earlier compilation is recorded with its descriptor's constant; each member's instantiation is
guarded by `builds`; the contribution's constructor takes `Provider<Host>` and calls `get()` at most once, after the
first passing `builds`; conditioning annotations, with their values, are copied onto `$Host$$Systems`, others are
not; generated classes declare only `static final` static fields of the immutable types listed under Modules. This
milestone adds no compile error.

**Runtime unit tests** (`ecs`):

- Filters applied to grouped, phase and standalone systems and to observers; a phase system excluded by its group, not
  by its phase; filtered members are never instantiated (their contribution's `create` sees `builds` false) and never
  hash-checked; a host whose members are all filtered out is never created (its provider's `get()` is never called) and
  a host with one member built and one filtered is created once; an observer and a system of one host share its
  instance; filters ANDed across calls; two hosts each with a `move`, in two groups of which the filter excludes one:
  only the other `move` is built.
- A phase system whose recorded group differs from its phase descriptor's, or whose phase has no descriptor, fails
  engine build whether the group filter accepts or excludes the recorded group.
- A group filtered empty returns an empty group; constraints naming filtered systems have no effect; `hasSystem` is
  false and `system` throws for a filtered system; a consumer left without its provider fails engine build naming
  the value.
- `requireGroups`: engine build fails naming the group when it is empty because of a group filter, a host filter, a
  condition, or because the annotation is no group of any system; it passes when only phase systems exist and when
  the group's systems are all inactive; `Standalone.class` throws `IllegalArgumentException`; a phase fails engine
  build naming its group; calls add up.
- An ArchUnit rule: every static field of a class in `be.imgn.ecs..` is `final` and of a primitive type, `String`, an
  enum, `Class` or `VarHandle`; any other field needs an entry in the rule, with its reason (today: `ApiAccess`'s
  bridges, set once by their API class's static initializer and holding no engine state; `EngineConfig.DEFAULTS`, an
  immutable value; empty arrays; stateless comparators and the `ApiAccess` bridges cached in `static final` fields).

**End-to-end tests** (`ecs-tests`), fixtures compiled and loaded through Milestone 12's harness:

- *Separate compilation*: components, then a user group and its phase, then hosts of systems and observers using
  them (a phase system among them), in three steps; engine built and ticked; the phase system's `groupType()` is the
  user group, and a group filter excluding that group removes it. The components recompiled with a changed layout
  and the rest not: engine build fails with the message above, for a stale system and for a stale observer.
  A component removed from the path: engine build fails naming it by binary name, before any system class is
  instantiated.
- *Module path*: two named fixture modules, components and the systems using them, compiled with both processors,
  their factories registered in their `module-info` by hand (from the service file of a first pass), run in a child
  JVM whose `--module-path` holds the fixtures, `ecs`, `ecs-testing`, `inject`, `gaia-core`, `jspecify`,
  `error_prone_annotations` and `assertj-core` (taken from the test's own class path): it builds an engine, ticks it
  and prints the expected world, then does the same through a `TestEngine` with an assertion. A second run with the
  components module recompiled to a changed layout: engine build fails, and the message names the systems module.
  The `ecs` descriptor exports exactly `be.imgn.ecs` and `be.imgn.ecs.spi` and opens nothing; `ecs-testing`'s
  exports only `be.imgn.ecs.testing`.
- *Conditions* (fixture in its own loader, so other tests' injectors never contain the conditional hosts): with
  `game.debug` set and unset, `DebugOverlay`'s systems, observers and handles are present or absent, and `hasSystem`
  agrees. Alternative providers (Milestone 6): two providers of one value on hosts with opposite conditions
  (`havingValue = "true"` and `havingValue = "false", matchIfMissing = true`): under each setting exactly one is
  built and consumers read its value. A conditional and an unconditional provider of one value: both compile; engine
  build fails naming the value when the condition holds and succeeds when it does not.
- *Several engines*: two injectors in one JVM, each with 2 workers, ticked concurrently from two loop threads for
  10 000 ticks: worlds independent and equal to single-engine runs; closing one leaves the other running.
- *`ecs-testing`*: every builder option and assertion, failure messages of each assertion (`component` on a dead
  entity and on one lacking `C`), `bind(EngineConfig.class, …)` rejected, `hosts` and `groups` ANDed with `config`'s
  filters, a host excluded by `hosts` never constructed (its constructor counter stays 0), the query cache reused across
  assertions with equal aspects, `close()` stopping workers.

**Exact zero-allocation test** extended: two engines built from separately compiled modules, each ticked on its own
loop thread with its workers, each with Milestone 1's warm-up and between-tick churn (20 000 iterations of tick plus
churn); allocated bytes of both loop threads and all workers over 2 000 further iterations: 0.

## Acceptance criteria

### Functional

- Every test above passes under `./mvnw verify` with the parent's checks.
- `ecs-testing` exports only `be.imgn.ecs.testing` and is usable on the module path (the child-JVM test).

### Performance

Layout checks and filters run at engine build, and `ecs-testing` is test code: no tick path changes.

- Every earlier benchmark still meets its thresholds; Milestone 1's `IterationBenchmark` passes Milestone 1's
  non-regression rule against the build before this milestone.
- `SeveralEnginesBenchmark`: an abstract class with one baseline per component shape (Milestone 1's method names:
  `accessor` and `accessorBaseline`, `field` and `fieldBaseline`) and `idiomaticBaseline`, over a
  `Scope.Thread` state holding one engine (its own injector) of 100k entities in one table running Milestone 1's
  `move`, and the baselines over arrays of their own; two subclasses, `OneThread` (`@Threads(1)`) and `TwoThreads`
  (`@Threads(2)`), so each engine runs on its own thread. Milestone 1's harness rules otherwise. A per-thread score is
  JMH's aggregate score divided by the thread count. Gate, in each shape: (library per-thread 2T / library 1T)
  ≥ 0.95 × (baseline per-thread 2T / baseline 1T), which isolates shared state in `ecs` from hardware effects (turbo,
  shared caches and memory bandwidth) that the baseline suffers too; and library / baseline at `TwoThreads` meets
  `IterationBenchmark`'s 100k threshold of that shape. The idiomatic ratios are reported. Allocation is measured
  exactly per thread (Milestone 1's harness): 0 bytes per tick in steady state on both loop threads.
- Engine build: reported only (time and allocation for 100 hosts of 3 systems each, with and without filters), since
  setup may be slow (vision §8.6).
