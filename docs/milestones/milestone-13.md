# Milestone 13: Modularity and testing support

## Scope

- **Layout hashes across separately compiled modules**: each component descriptor exposes a hash of its field layout;
  each generated system and observer class records the hashes of the components it was compiled against; engine build
  fails with a clear message when they differ or when a component has no descriptor on the path (vision §7.18
  "Separate compilation").
- **Module path**: the `ecs` runtime and user applications run as named JPMS modules, without reflection or opened
  packages; generated factories registered with inject's `register-factories` goal or by hand (vision §7.18 "Module
  path", §5).
- **Conditions copied onto contributions**: the host's conditioning annotations are copied onto `$Host$$Systems`, so a
  host excluded by an inject condition takes its systems and observers with it (vision §4.1 "Contribution", §7.18
  "Composing an engine").
- **`EngineConfig` filters by group or host**: systems of excluded groups or hosts, and observers of excluded hosts,
  are not built; standalone systems are filtered by host only (vision §7.18;
  [standalone-systems](../decisions/standalone-systems.md)).
- **Required groups**: `EngineConfig.requireGroups(Class<? extends Annotation>...)` makes engine build fail when a named
  group ends up with no system, which tells an excluded or mistyped group from an intentionally empty one (vision
  §7.1).
- **Several engines**: one injector per engine, several in one process, ticked from different loop threads, sharing
  no mutable state (vision §7.18 "Several engines").
- **`hasSystem` for optional features**: loop code that ticks a system of an optional feature tests
  `engine.hasSystem(host, method)` first (vision §7.18, §7.1).
- **`ecs-testing`**: a test engine builder over `Injector.builder()` and AssertJ assertions on worlds and entities
  (vision §5, §7.17).

## Non-goals

- Component ids fixed at compile time or persisted across runs: ids stay assigned when the `World` is built (vision
  §7.18); snapshots use names (Milestone 12).
- Keeping a filtered host out of the inject graph: `EngineConfig` filters stop its systems from being built, but inject
  still creates the host, because its contribution depends on it; conditions remove both.
- Per-injector condition properties (see Prerequisites).
- Hot-reloading modules, or adding and removing modules after engine build.
- Testing helpers for processors (gaia-processing-testing covers them) and allocation assertions in `ecs-testing`.

## Modules

- **`ecs-processor`**: computes the layout hash of every component (64-bit FNV-1a over a canonical string of the tag
  and relation flags and, per field in declaration order, its name, kind, type binary name and `@EntityRef` flag) and
  emits it as the descriptor's `LAYOUT_HASH` constant; records, in every system and observer class, the (binary name,
  hash) pair of every component it uses, reading `LAYOUT_HASH` from descriptors compiled earlier
  (`VariableElement.getConstantValue()`) and computing it for components of the same compilation; copies every host
  annotation meta-annotated `@ConditioningAnnotation` (by qualified name) onto the contribution with gaia's
  `Annotation.of(AnnotationMirror)`.
- **`ecs`**: engine-build check of the recorded hashes; `EngineConfig.hostFilter` and `groupFilter`, applied before
  ordering, value and graph checks; the module descriptor reviewed (exports `be.imgn.ecs` and `be.imgn.ecs.spi`
  only, no `opens`); `inject-maven-plugin`'s `register-factories` goal bound in `process-classes`, so the descriptor
  provides the factories of `World`, `Engine` and the default bindings.
- **`ecs-testing`**: `TestEngine`, `EcsAssertions`, `WorldAssert`, `EntityAssert`; module `be.imgn.ecs.testing`;
  dependencies `ecs`, `inject` and `assertj-core` (compile scope, version from the parent's AssertJ BOM).
- **`ecs-tests`**: separate-compilation, module-path, condition, filter and several-engine tests, and the tests of
  `ecs-testing` (which needs user code compiled through both processors, already configured here); depends on
  `ecs-testing`.
- **`ecs-benchmarks`**: `SeveralEnginesBenchmark`.
- POMs: `inject-maven-plugin` at `${inject.version}` in the `ecs-parent` plugin management, used by `ecs`;
  `assertj-core` and `inject` in `ecs-testing`; `ecs-testing` in `ecs-tests`; `archunit-junit6` (managed by the
  parent) as a test dependency of `ecs`.

## API sketch

```java
package be.imgn.ecs;

public final class EngineConfig {                 // each method returns a changed copy
    // A system is built if its host passes hostFilter and, unless standalone, its group passes groupFilter.
    // Observers are built if their host passes hostFilter. Both default to accepting everything.
    public EngineConfig hostFilter(Predicate<? super Class<?>> hosts);
    public EngineConfig groupFilter(Predicate<? super Class<? extends Annotation>> groups);
    public EngineConfig requireGroups(Class<? extends Annotation>... groups);   // fail engine build if one is empty
}
```

Generated: `public static final long LAYOUT_HASH` in `$Position$$Component`; in system and observer classes, the
recorded pairs reported to engine build through `GeneratedSystem` (`be.imgn.ecs.spi`). Engine build fails, naming the
host and method, the component, both hashes and the module to recompile, before any system runs: without the check,
a stale `load`/`store` call would fail with a `NoSuchMethodError` on the first tick.

```java
package be.imgn.ecs.testing;

public final class TestEngine implements AutoCloseable {
    public static Builder builder();
    public Engine engine();
    public World world();
    public Injector injector();
    public void tick(Class<? extends Annotation> group, float delta);    // engine.systems(group).tick(delta)
    @Override public void close();                                       // closes the injector, stopping workers

    public static final class Builder {
        public <T> Builder bind(Class<T> type, T instance);              // Injector.builder().bind(...)
        public Builder config(EngineConfig config);                      // default: EngineConfig.defaults()
        public Builder hosts(Class<?>... hosts);                         // only these hosts: a host filter
        public Builder groups(Class<? extends Annotation>... groups);    // only these groups: a group filter
        public TestEngine build();
    }
}

public final class EcsAssertions {
    public static WorldAssert assertThat(World world);
}

public final class WorldAssert extends AbstractAssert<WorldAssert, World> {
    public WorldAssert hasEntityCount(int expected);
    public WorldAssert hasNoEntities();
    public WorldAssert hasEntitiesMatching(Aspect aspect, int expected);  // world.query(aspect).count()
    public EntityAssert entity(long entity);
}

public final class EntityAssert extends AbstractAssert<EntityAssert, Long> {
    public EntityAssert isAlive();
    public EntityAssert isDestroyed();
    public EntityAssert has(Class<?>... components);                       // tags included
    public EntityAssert doesNotHave(Class<?>... components);
    public <C> ObjectAssert<C> component(Class<C> type);  // a fresh instance read through world.store(type)
}
```

## Usage examples

Components and systems in separate Maven and JPMS modules:

```java
// module game.core
@Component
public final class Position { public float x; public float y; }

// module game.physics, compiled against game.core
public final class Movement {
    @Update
    void move(Position position, @Read Velocity velocity, @Delta float delta) { ... }
}
```

```java
module game.physics {
    requires be.imgn.ecs;
    requires game.core;
    // provides be.imgn.inject.context.Factory with ...: added by inject-maven-plugin's register-factories goal
}
```

If `game.core` gains a field in `Position` and `game.physics` is not recompiled, engine build fails:

```
Movement.move (module game.physics) was compiled against component game.core.Position with layout 0x3c1f…,
but game.core.Position on the path has layout 0x9a07…: recompile game.physics
```

A feature excluded by an inject condition, its systems going with the host:

```java
@ConditionalOnProperty(value = "game.debug", havingValue = "true")
public final class DebugOverlay {
    @Render
    void drawBounds(@Read Position position, @Read Hitbox hitbox) { ... }

    @Standalone
    void dumpStats() { ... }
}

// loop code: the standalone system exists only when the feature is on
var dump = engine.hasSystem(DebugOverlay.class, "dumpStats")
        ? Optional.of(engine.system(DebugOverlay.class, "dumpStats"))
        : Optional.<SystemHandle<DebugOverlay>>empty();
```

A headless server excluding the render group and a host, through `EngineConfig`:

```java
var config = EngineConfig.defaults()
        .groupFilter(group -> group != Render.class)
        .hostFilter(host -> host != Interpolation.class);   // its @PreRender provider; consumers are all @Render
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

Testing a host with `ecs-testing`:

```java
@Test
void moveAppliesVelocity() {
    try (var test = TestEngine.builder()
            .bind(PhysicsSettings.class, new PhysicsSettings(1f))
            .hosts(Movement.class)
            .build()) {
        var world = test.world();
        long entity = world.create();
        world.add(entity, new Position());
        var velocity = new Velocity();
        velocity.dx = 2;
        world.add(entity, velocity);

        test.tick(Update.class, 0.5f);

        assertThat(world).entity(entity).isAlive().has(Position.class, Velocity.class)
                .component(Position.class).extracting(p -> p.x).isEqualTo(1f);
        assertThat(world).hasEntitiesMatching(Aspect.with(Position.class).without(Frozen.class), 1);
    }
}
```

## Dependencies

- **Milestone 1**: descriptors, contributions, `EngineConfig`, the `World`/`Engine` beans, the `ecs` module.
- **Milestone 2**: `world.store(...)` between ticks and tags (assertions).
- **Milestone 3**: `world.query(Aspect...)` and `count()` (assertions), aspects in recorded component uses.
- **Milestone 4**: groups, phases, ordering constraints recorded by binary name (absent targets without effect).
- **Milestone 5**: `engine.hasSystem`, `engine.system`, standalone systems.
- **Milestone 6**: value descriptors and the missing-provider check that filters can trigger.
- **Milestone 8**: observers, filtered by host and carrying recorded hashes.
- **Milestone 11**: worker threads (several engines each with workers; `TestEngine.close()` stops them).

Milestones 7, 9, 10 and 12 add component uses that the hashes cover, but nothing here requires them.

## Prerequisites from gaia and inject

Relied on, present in the published versions: inject 0.1.1 `@ConditioningAnnotation`, `@ConditionalOnProperty`,
condition evaluation on generated factories, `Injector.builder().bind(...)` overrides, `Injector.close()` running
`@PreDestroy`, `inject-maven-plugin` 0.1.1 `register-factories` (patches or generates the module descriptor in
`process-classes`); gaia-processing 0.1.2 `Annotation.of(AnnotationMirror)` for copying annotations;
gaia-processing-testing 0.1.2 `TestCompiler` and `Compilation.generatedFiles()` (class files included) for compiling
modules in sequence.

**Missing: per-injector condition properties.** In inject 0.1.1, conditions read only `System.getProperty`
(`DefaultContext.systemProperties()`); the constructor taking a property map is package-private and
`Injector.Builder` offers no property. Two engines in one JVM composed by `@ConditionalOnProperty` (a client and a
server) cannot differ, and tests that vary properties race when run concurrently.

- *Proposed API*: `Injector.Builder.property(String name, String value)` and `properties(Map<String, String>)`,
  consulted by the `ConditionContext` before system properties; `TestEngine.Builder.property(...)` would delegate
  to it.
- *Workaround inside ecs*: compose engines that differ within one JVM with `EngineConfig` filters (hosts are still
  created; see Non-goals); tests that set system properties hold JUnit's
  `@ResourceLock(Resources.SYSTEM_PROPERTIES)` and restore them.

## Test requirements

**Processor tests** (gaia-processing-testing): `LAYOUT_HASH` equal for identical layouts in different compilations
and different for each single change (field added, removed, renamed, reordered, retyped, `@EntityRef` toggled, tag to
data); system and observer classes record the pairs of every component they use (parameters, `@Nullable`, aspects,
`Store`, `Query`, `@Changed`/`@Added`, observed components); a component from an earlier compilation is recorded with
its descriptor's constant; conditioning annotations, with their values, are copied onto `$Host$$Systems`, others are
not. This milestone adds no compile error.

**Runtime unit tests** (`ecs`): filters applied to systems, standalone systems and observers; a group filtered empty
returns an empty group; constraints naming filtered systems have no effect; a consumer left without its provider fails
engine build naming the value; an ArchUnit rule that `be.imgn.ecs` has no non-final static field outside constants.

**End-to-end tests** (`ecs-tests`):

- *Separate compilation*: components, then systems, compiled in sequence with gaia-processing-testing, loaded through
  a class loader set as the context class loader (inject's `ServiceLoader`), engine built and ticked; the components
  recompiled with a changed layout and the systems not: engine build fails with the message above; a component
  removed from the path: engine build fails naming it.
- *Module path*: a named fixture module compiled with both processors, its factories registered in its
  `module-info` (by hand, from the service file of a first pass), run in a child JVM with `--module-path` holding the
  fixture, `ecs`, `inject` and `gaia-core`: it builds the engine, ticks, and prints the expected world; the `ecs`
  module descriptor exports exactly `be.imgn.ecs` and `be.imgn.ecs.spi` and opens nothing.
- *Conditions*: with the property set and unset (under the resource lock), the host's systems, observers and
  handles are present or absent, and `hasSystem` agrees.
- *Several engines*: two injectors in one JVM, each with 2 workers, ticked concurrently from two loop threads for
  10 000 ticks: worlds independent and equal to single-engine runs; closing one leaves the other running.
- *`ecs-testing`*: every builder option and assertion, failure messages of each assertion, `close()` stopping workers.

**Exact zero-allocation test** extended: two engines built from separately compiled modules, each ticked on its own
loop thread with its workers; allocated bytes of both loop threads and all workers over 1 000 ticks after warm-up: 0.

## Acceptance criteria

### Functional

- Every test above passes under `./mvnw verify` with the parent's checks; `ecs` builds with `register-factories`.
- `ecs-testing` exports only `be.imgn.ecs.testing` and is usable on the module path (covered by the child-JVM test
  running one `TestEngine`).

### Performance

Layout checks and filters run at engine build, and `ecs-testing` is test code: no tick path changes.

- Every earlier benchmark still meets its thresholds; Milestone 1's per-entity iteration benchmark scores at least
  0.98 × its result before this milestone on the same machine.
- `SeveralEnginesBenchmark`: two engines of 100k entities each, Milestone 1's `move` system, no workers; JMH
  `@Threads(2)` with one engine per thread (`Scope.Thread`) against `@Threads(1)`: per-thread throughput ≥ 0.90 × the
  single-engine throughput on a machine with at least 4 physical cores (no shared state or contention between
  engines); `gc.alloc.rate.norm` < 0.01 B/op.
- Engine build: reported only (time and allocation for 100 hosts of 3 systems each), since setup may be slow (vision
  §8.6).
