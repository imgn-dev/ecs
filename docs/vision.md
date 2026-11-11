# ecs — Vision

`ecs` is an entity-component-system library for Java 25. Users declare components as interfaces of accessors and write
annotated methods for systems. An annotation processor built on `gaia-processing` generates the storage access, the
iteration loops and the wiring, and the [inject](https://github.com/imgn-dev/inject) framework assembles everything
before the first `tick`. The developer experience is simple because the generator absorbs the complexity.

This document fixes the goals, the system model, the architecture and the principles every milestone builds on.
Design decisions are indexed in [DECISIONS.md](DECISIONS.md), each with its own record under `decisions/`.

## 1. Goals

1. **Runtime speed above everything once `tick` has run.** The hot path (anything reachable from a `tick` call)
   allocates nothing in steady state, uses no reflection and no boxing, has no per-entity virtual dispatch and no
   megamorphic call site that generated code can avoid, and iterates dense primitive arrays.
2. **A simple developer experience.** A component is an interface of properties. A system is a method whose parameters
   say what it needs. A group of systems is ticked with one call.
3. **The user owns the main loop.** The engine never assumes when, how often, or in which order groups are ticked, nor
   that the world is unchanged between ticks.
4. **Ordinary dependency injection.** Classes that define systems are inject beans: they receive services and
   configuration, and can be injected elsewhere. Wiring costs nothing on the hot path.
5. **Errors at compile time where possible.** A malformed component, system or aspect is a compile error with a
   message on the offending element, not a runtime surprise.
6. **Measured performance.** Every speed claim is backed by a JMH benchmark with explicit throughput and allocation
   criteria.

## 2. Non-goals

- **Owning the main loop**, frame pacing, fixed-step loops, rendering, input, networking or asset loading. The engine
  ticks groups and single systems when told to; everything around that is user code.
- **Reflection-based discovery** of components or systems at runtime. Everything is generated at compile time and
  found through inject (which uses `ServiceLoader`).
- **Preview or incubator JDK features.** Java 25 has the Vector API as an incubator module; value classes are not in
  it at all. See [no-preview-features](decisions/no-preview-features.md).
- **Mutating the world from arbitrary threads.** The engine is driven by one thread (the loop thread); parallelism
  happens inside `tick`, under the engine's control.
- **Classes, records or immutable types as components.** Components are interfaces implemented by generated views
  over the columns, measured faster than copying plain classes in and out of reusable instances, and constructing a
  record per entity per tick allocates; see [accessor-components](decisions/accessor-components.md).
- **Releases and versioning.** Out of scope for this document.

## 3. The system model

### 3.1 Restated

This restates the system model the project owner set out, and is the model the whole design serves.

- **A system is an annotated method.** Its parameters declare what it needs: usually components, sometimes other
  things such as the time delta. One user class may define several systems. Components are user types: the owner's
  brief says classes, and the owner chose interfaces of accessors by measurement (section 10.1).
- **User classes are managed by inject.** A class that defines systems can have its dependencies injected (services,
  configuration, other user classes), and user classes can themselves be injected elsewhere. Wiring happens while the
  engine is being prepared, before the first `tick`, so it may be slower; it adds no cost to the hot path.
- **The user ticks groups of systems in their own main loop.** Within a group, systems run in a defined order:

  ```java
  var engine = ...;
  var updateSystems = engine.systems(/* something that defines "update" */);
  var renderSystems = engine.systems(/* something that defines "render" */);

  while (running) {
      // arbitrary user code
      updateSystems.tick(updateDelta);
      // arbitrary user code
      renderSystems.tick(renderDelta);
      // arbitrary user code
  }
  ```

- **The user owns the main loop; the engine does not.** Arbitrary user code may run before, between and after the
  `tick` calls, including code that creates or destroys entities, adds or removes components, or activates and
  deactivates systems. Groups may be ticked in any order, at different rates, with different deltas, or skipped
  entirely on some iterations. The design never assumes that one group's tick is immediately followed by another's,
  or that the world is unchanged between ticks.
- **A system can also be defined outside any group**, with its own annotation, and is then ticked on its own.
- **One system can be obtained from the engine by its class and method name**, so system method names are unique
  within a class. The system gives access to the instance (the bean) it runs on, has an optional group, can be ticked
  on its own, and other systems, of any class or its own, can be ordered before or after that precise system.
- **Parallelism comes from a graph** of the systems of each group, built to see which of them can run at the same
  time.
- **A basic lifecycle ships with ecs**: two groups with phases. `update.tick(updateDelta)` runs every `@PreUpdate`
  system, then every `@Update` system, then every `@PostUpdate` system; `render.tick(renderDelta)` does the same with
  `@PreRender`, `@Render` and `@PostRender`. The delta stays a `tick` argument.
- **A system can provide a value** (such as `@RenderAlpha float renderAlpha`) that later systems take as a parameter
  with the same annotation, without boxing.

### 3.2 Elaborated

**Components** are interfaces of mutable properties, marked `@Component` so that the processor generates their
storage code in their own module ([component-marker](decisions/component-marker.md),
[accessor-components](decisions/accessor-components.md)):

```java
@Component
public interface Position {
    float x();
    void x(float x);
    float y();
    void y(float y);

    default void translate(float dx, float dy) {   // default methods are helpers, not properties
        x(x() + dx);
        y(y() + dy);
    }
}

@Component
public interface Velocity {
    float dx();
    void dx(float dx);
    float dy();
    void dy(float dy);
}

@Component
public interface Scale {
    float factor();
    void factor(float factor);

    @Defaults                                      // run once per world: every new Scale starts at 1
    default void defaults() {
        factor(1f);
    }
}

@Component
public interface Enemy {}          // no properties: a tag
```

A property is a getter `T name()` and a setter `void name(T value)` of the same type, a primitive, an enum or another
reference type (parameterized ones such as `List<Item>` included, raw ones rejected); every abstract method belongs to
one property, declares no checked exception and is not varargs. Property annotations (`@Nullable`, `@EntityRef`,
`@NotSerialized`) go on the getter, and the setter parameter's nullness must agree with the getter's. A few names
are reserved: those of `Object`'s methods, and those of the members generated views inherit from `ComponentView`
(section 4.1), so a property never clashes with them. Serialized components serialize primitives, `String`, enums and
entity references; other reference properties are marked `@NotSerialized` (section 7.14). Default, static and private
methods are allowed; the interface is not generic and extends no interface. New components start at the zero values
(`0`, `false`, `null`) or at the values the optional `@Defaults` method sets; a reference property not declared
`@Nullable` must be non-null after it (without `@Defaults`, it fails the world's build), while setters do not check.
Default reference values are shared by every component created from them, so they should be immutable (a mutable
`List` is better `@Nullable` and set per entity). Values are never passed as instances: systems receive *views*
(generated classes implementing the interface over the columns, section 4.3), every add (`world.add`, store adds,
recorded or immediate) returns a view on the new values to set them through, and templates pass one to a consumer.
References are stored as they are. Copying a component between entities reads its properties into locals, since a
store hands out one view at a time (section 7.5).

**Groups** are defined by annotations marked with the meta-annotation `@GroupingAnnotation`. The annotation is both
the marker of a system method and the key of its group, following the `@ScopingAnnotation` / `@SubscribingAnnotation`
pattern of inject and gaia ([group-annotations](decisions/group-annotations.md)). A group can have **phases**,
annotations marked `@PhaseAnnotation` that name their group and their place before or after the group annotation (its
main phase) or another phase of it; one tick of the group runs its phases in that order
([group-phases](decisions/group-phases.md)). ecs ships the basic lifecycle, declared exactly like user groups:

```java
@GroupingAnnotation                      // parallel once worker threads are configured (section 7.11)
@Target(ElementType.METHOD)
public @interface Update {}

@PhaseAnnotation(group = Update.class, before = Update.class)
@Target(ElementType.METHOD)
public @interface PreUpdate {}

@PhaseAnnotation(group = Update.class, after = Update.class)
@Target(ElementType.METHOD)
public @interface PostUpdate {}

@GroupingAnnotation(parallel = false)    // always sequential, on the loop thread (the graphics thread, typically)
@Target(ElementType.METHOD)
public @interface Render {}

// @PreRender and @PostRender likewise, around @Render.
```

Users declare their own groups and phases the same way, including further phases of the shipped groups (an
`@LateUpdate` after `@PostUpdate`, say); a group that must stay on the loop thread declares
`@GroupingAnnotation(parallel = false)`.

**Systems** are methods of ordinary classes, annotated with a group or phase annotation. The class is an inject bean:

```java
public final class Movement {
    private final PhysicsSettings settings;
    private int frames;

    @Inject
    public Movement(PhysicsSettings settings) {
        this.settings = settings;
    }

    // Per-entity system: runs once for every entity that has a Position and a Velocity.
    @Update
    void move(Position position, @Read Velocity velocity, @Delta float delta) {
        position.translate(velocity.dx() * delta, velocity.dy() * delta);
    }

    // Per-entity system with a filter and the entity handle.
    @Update
    @Without(Frozen.class)
    void friction(Velocity velocity, @EntityId long entity) {
        velocity.dx(velocity.dx() * settings.friction());
        velocity.dy(velocity.dy() * settings.friction());
    }

    // A system that touches no entity: runs once per tick of its group.
    @Update
    void countFrames() {
        frames++;
    }

    // An interval system: runs once enough delta has accumulated.
    @Update
    @Interval(0.5f)
    void autosave(@Delta float delta) { ... }
}
```

**Standalone systems** are defined outside any group with `@Standalone` and ticked on their own through their handle
([standalone-systems](decisions/standalone-systems.md)). The name avoids `@System`, which would shadow
`java.lang.System` in every host that imports it:

```java
public final class Navigation {
    @Standalone
    void rebuildPaths(@Read Position position, @Read Obstacle obstacle) { ... }   // ticked when the user decides
}
```

System method names are unique within a class, whether grouped or standalone: two system methods named `move` in one
class are a compile error, so a class and a method name identify one system.

**Provided values.** A value annotation, marked `@ValueAnnotation` with the value's type, names a value that one
system provides by returning it and later systems take as a parameter carrying the same annotation
([provided-values](decisions/provided-values.md)):

```java
@ValueAnnotation(float.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface RenderAlpha {}

public final class Interpolation {
    private final FixedStep step;

    @Inject
    public Interpolation(FixedStep step) {
        this.step = step;
    }

    @PreRender
    @RenderAlpha
    float renderAlpha() {                   // the provider: a no-entity system returning the value
        return step.remainder() / step.length();
    }
}

public final class Sprites {
    @Render
    void place(Sprite sprite, @Read Position position, @Read Previous previous, @RenderAlpha float alpha) { ... }
}
```

The value lives in a typed slot held by the value's descriptor (an inject singleton), a final class per kind
(`FloatValue` with a `float` field, likewise for every primitive type, and `ObjectValue<T>` for references), so neither
the provider nor the consumers box it.

**Parameters are resolved by type, except the delta and the entity handle, which are annotated**
([parameter-annotations](decisions/parameter-annotations.md)):

| Parameter | Receives |
|---|---|
| a `@Component` interface `C` (not a tag) | the entity's `C`, as a view on its row: getters read the columns, setters write them at once; with `@Read`, setters throw `UnsupportedOperationException` |
| `@Nullable C` (jspecify) | the entity's `C`, or `null` if it has none: an optional component |
| `@Delta float` | the delta given to `tick(float)` (for an interval system, the interval) |
| `@EntityId long` | the entity handle |
| `@V T`, where `@V` is a value annotation of type `T` | the value most recently provided (section 7.19) |
| `Commands` | a buffer of deferred structural changes |
| `Store<C>` (tags included; `RelationStore<C>` for relationships) | typed access to `C` on any entity: read, write, and structural changes through `Commands` |
| `Query` (with aspect annotations on the parameter) | read-only iteration over another set of entities |
| `World` | read access to the world (entity liveness, counts) |

Anything else is a compile error naming the parameter, including a primitive without `@Delta`, `@EntityId` or a value
annotation, `@Delta` or `@EntityId` on any other type, and a value annotation on a parameter of another type than its
declared one. `@EntityId` is legal only in per-entity systems (it does not make a
system per-entity) and in observers; each of the two annotations appears at most once, and never with `@Read`. Services
and configuration are not parameters: they are
injected into the class, as `PhysicsSettings` above.

**System kinds** follow from the signature ([system-kinds](decisions/system-kinds.md)):

- A **per-entity system** has at least one non-optional component parameter or an annotation that requires a
  component (`@With`, an aspect, `@Changed`, `@Added`). It runs once per matching entity. A system whose only
  components are `@Nullable` would match every entity and is a compile error.
- A **no-entity system** has neither. It runs once per tick of its group.
- An **interval system** carries `@Interval(amount)`. Each tick does `accumulator = min(accumulator + delta,
  2 * amount)`; if `accumulator >= amount`, the system runs once (per entity, or once, by its signature) with `amount`
  as its delta, and `amount` is subtracted. It therefore runs at most once per tick, keeps the remainder (0.3 s ticks
  with a 0.5 s interval run it at 0.6 s, 1.2 s, 1.5 s, 2.1 s…, averaging every 0.5 s), and after a long stall runs
  once and
  catches up by at most one more run.

**Engine setup and the loop.** The engine is an inject singleton provided by the `ecs` runtime:

```java
try (var injector = Injector.create()) {
    var engine = injector.getInstance(Engine.class);
    var world = engine.world();
    var update = engine.systems(Update.class);
    var render = engine.systems(Render.class);
    var move = engine.system(Movement.class, "move");        // SystemHandle<Movement>, looked up once, at setup
    var paths = engine.system(Navigation.class, "rebuildPaths");   // SystemHandle<Navigation>, standalone
    Movement movement = move.bean();                          // the instance move runs on

    for (int i = 0; i < 10_000; i++) {
        long entity = world.create();
        world.add(entity, Position.class).x(i);    // a view on the new row, valid until the next World call
        world.add(entity, Velocity.class).dx(1);
    }

    while (running) {
        input.poll();
        update.tick(updateDelta);       // @PreUpdate, @Update, then @PostUpdate systems
        if (frameDue()) {
            render.tick(renderDelta);
        }
        if (level.changed()) {
            paths.tick(updateDelta);    // one system's own tick
        }
        if (input.pausedChanged()) {
            if (input.paused()) { move.deactivate(); } else { move.activate(); }
        }
    }
}   // closing the injector stops the engine's workers
```

**Defined order.** Within a group, the order is fixed when the engine is built: explicit constraints first, then a
deterministic default ([scheduling](decisions/scheduling.md)):

```java
public final class Combat {
    @Update
    @After(Movement.class)                              // after every @Update system of Movement
    @Before(value = Effects.class, method = "explode")  // before that precise system
    void collide(@Read Position position, @Read Hitbox hitbox, @EntityId long entity,
                 @ActiveEnemy Query enemies, @Read Store<Position> positions, Store<Health> healths) { ... }

    @Update
    @Before(method = "collide")                         // a system of this class, despite declaration order
    void aim(Targeting targeting, @Read Position position) { ... }
}
```

Java annotations take no positional pairs, so `@Before(Effects.class, "explode")` cannot compile; the precise form
names the `method` element, and without a class it names a system of the declaring class. The order is defined per
system (section 7.9): constraints are hard, and among the systems free to run next, the one with the lowest host binary
name, then declaration index, goes first. Here `aim` (in `Combat`, which sorts before `Movement`) runs before
Movement's systems, and `collide` after them. The order does not depend on class-path order or `ServiceLoader`
order. Wherever systems run in parallel, the result is that of running
them one after the other in that order, under the contract of section 7.11.

## 4. Architecture

```
 compile time                                       engine build (before the first tick)        hot path
 ─────────────                                      ──────────────────────────────────          ────────
 @Component Position ──ecs-processor──► Position descriptor + Store<Position> subclass ──► World (ids, tables)
 class Movement { @Update move(..) } ──► Movement contribution (@Inject, @IntoSet)  ──inject──►  Engine
                                         one system class per method                             ├─ SystemGroup Update
                                              │                                                  │    schedule, workers
                                       inject-processor (later round)                            └─ SystemGroup Render
                                         factories for the host and the contribution                  tick(delta) ──► loops
```

Generated types are named with gaia's `ClassName.generatedName`, which appends `$$` and the kind: for `Movement`,
the contribution is `$Movement$$Systems` and the system class of `move` is `$Movement$$move$$System`; for `Position`,
`$Position$$Component` and `$Position$$Store`. Users never name them.

### 4.1 Compile time: what the processor generates

`ecs-processor` is a `StepProcessor` (gaia-processing) with steps for components, aspects and groups, and hosts.
Like inject's processor, it claims no annotation.

- **Component descriptor** (`$Position$$Component`, public final, in the component's package, contributed with
  `@IntoSet`): the property layout (one column per property, with its kind and whether it is an `@EntityRef`); the
  binary codec; the defaults (the `@Defaults` method run on a view of the world's defaults row); and the factories of
  the views and the typed store.
- **Views** (`$Position$$View`, `$Position$$ReadView` and, with change detection, `$Position$$TrackedView`; public
  final, in the component's package, implementing `Position` and extending `ComponentView`): fields holding the
  component's column arrays, taken once per table by `attachView(table, column)`, and the current row, set once per
  entity by `pointAt(row)`; each accessor is one array access (a tracked setter adds a bit compare and a stamp), small
  enough to inline at the user's call site. The view remembers the column holder it was attached to, so a store
  re-attaches it only when that changes. `ComponentView`'s member names are reserved: the processor rejects a
  property that would clash with one. The `@EntityRef` setters of views on live rows reject provisional handles (one
  bit test), which only command buffers may hold (section 7.3)
  ([accessor-components](decisions/accessor-components.md)).
- **Typed store** (`$Position$$Store extends Store<Position>`, final): every operation (`get`, `has`, `add` and
  `remove` through `Commands`, cursor access, and, on stores the world owns, immediate adds and removes) implemented
  with its own views and direct calls into the descriptor. A
  user call site such as `positions.get(entity)` always sees this one receiver class, so it is monomorphic
  ([typed-stores](decisions/typed-stores.md)). The engine creates one store instance per system (and per worker), each
  carrying the system's change stamp (section 7.7); they are all the same final class.
- **System class**, one per system method (`$Movement$$move$$System extends GeneratedSystem`, final, in the host's
  package): the iteration loop (section 4.3), its views as final fields, and the declared access, aspect, group,
  ordering constraints and flags as constants reported to the engine. The loop has one body. Per table, the presence of
  each `@Nullable` component, and for each writable component whether the table tracks it (which picks the plain or
  the tracked view), are locals, so the per-row branches on them are perfectly predictable (and unswitched by C2 when
  it can); the code does not grow with the parameter count.
  - *`Commands`, `Store`, `Query`, `World` parameters*: instances handed to the constructor by the engine, passed
    straight through.
  - *Interval systems*: the accumulator check before the loop.
  - *Value parameters*: the slot (a `FloatValue`, say, a final class) handed to the constructor; its field is read
    once per run into a local. *Providers*: the returned value stored into the slot's field.
  - *`@Parallel` systems*: a `run(table, fromRow, toRow)` entry point; the engine creates one instance of the system
    class per worker, each with its own views and stores, and one command buffer per chunk.
- **Observer class**, one per observer method: batch methods over the entities an event affects (section 7.8).
- **Contribution** (`$Movement$$Systems`, public final, in the host's package): an `@Inject` constructor taking a
  `Provider` of the host, `@IntoSet(SystemContribution.class)`, and a factory method that creates the host's system
  and observer classes with `new` given the engine's component ids, so the engine never uses reflection. The factory
  method obtains the host once, when the first of its members passes the engine's filters (section 7.18), and shares
  it among them, so a host whose members are all filtered out is never created; its dependencies must still be bound,
  because inject checks every binding when the injector is created. The host's conditioning
  annotations (such as `@ConditionalOnProperty`) are copied onto it, so a host absent from the graph takes its systems
  with it.

inject's processor, which runs in the same compilation, sees the generated contributions in the next round and
generates their factories, plus a default factory for each host without an `@Inject` constructor (inject's
`PlanStage` does this for in-compilation dependencies with an accessible no-argument constructor).

- **Phase and value descriptors** (`$PreUpdate$$Phase`, `$RenderAlpha$$Value`, public final, contributed with
  `@IntoSet`), one per `@PhaseAnnotation` and `@ValueAnnotation` type: a phase's group and its `before`/`after`
  relations, a value's kind and type, by binary name. The engine thus knows every phase and value whose module is on
  the path, used by a system or not, without reflection; generated system classes also record the value types they
  were compiled against, so a value recompiled with another type fails engine build with a clear message, as
  component layouts do (section 7.18).

The processor checks everything it can: component properties (their shape, types and serializability), parameter types,
conflicting annotations, aspects that can never match (`@With(A)` and `@Without(A)`), two system methods with the same
name in one class, a method carrying two group or phase annotations or one of them with `@Standalone`, ordering targets
(section 7.9), ordering and phase cycles within the compilation, value annotations (section 7.19), writes that
`@Parallel` makes unsafe (section 7.11), and inject interception: an intercepting annotation on a system method, or on
its class (whose class-level sweep would intercept the system methods), is an error, because interception allocates per
call. The meta-annotations `@GroupingAnnotation`, `@PhaseAnnotation`, `@ValueAnnotation` and `@AspectAnnotation`, and
`@Standalone`, are retained in class files, so the processor recognizes groups, phases, values, aspects and standalone
systems declared in other modules, including the systems an ordering constraint names. A standalone system uses the same
generated system class as a grouped one.

### 4.2 Engine build

`World` and `Engine` are `@Singleton` beans of the `ecs` runtime with `@Inject` constructors (the implementation classes
`@ExposeAs` their interfaces). `World` depends only on the set of component descriptors and `EngineConfig`: building it
assigns each component an `int` id, in a deterministic order (by binary name), and builds the layouts, the defaults rows
(running each `@Defaults` method once and checking non-null reference properties), the stores and the empty-table
root. Hosts may inject `World` directly. `Engine` depends on `World`, the sets of `SystemContribution`s,
phase descriptors and value descriptors, and `EngineConfig`; hosts that need it inject `Provider<Engine>`, since it
depends on them. Its `@PreDestroy` method stops the workers when the injector closes; `Engine.close()` does the same.
`EngineConfig` is a `@Default` binding that users override with `Injector.builder().bind(...)`, and the component,
contribution and value-descriptor sets have `@Default` empty providers, so an application with no systems, components or
provided values still builds (the phase set needs none: `ecs` always contributes its shipped phases). Building the
engine:

1. merges the phase and value descriptors, rejecting phase cycles and checking value types; each value's slot is a
   field of its descriptor, a `@Singleton` bean created by inject during engine build (section 7.19);
2. calls each contribution's factory method, given the component ids and the value slots, to create the system and
   observer instances;
3. indexes every system by host class and method name, for handles (section 7.1); checks one provider per value and
   a provider for every consumed value;
4. per group, orders the systems (explicit, phase and provider constraints), computes the access conflicts and builds
   the group's graph (section 7.11);
5. if `EngineConfig` has a user-provided `ThreadFactory`, creates the worker threads with it (section 7.11); each worker
   allocates its own per-worker system instances, views and command buffers on its own thread, so they land in its
   thread-local allocation buffer, away from other workers' (section 7.11).

Nothing found during this step is looked up again on the hot path.

### 4.3 Hot path

`SystemGroup.tick(float delta)` runs the group's graph, all phases included (`SystemHandle.tick(float delta)` runs its
one system the same way). For each active system, the scheduler calls the generated
system's public `run` method once; the system iterates its own array of matching tables (one virtual call per system per
tick, never per entity). The generated loop walks
the system's matching tables, and for each table, its rows:

```java
// Generated for Movement.move(Position, @Read Velocity, @Delta float), Position untracked — simplified.
public final class $Movement$$move$$System extends GeneratedSystem {
    private final Movement host;
    private final $Position$$View position = new $Position$$View();         // views, reused for every entity
    private final $Velocity$$ReadView velocity = new $Velocity$$ReadView();

    @Override
    public void run(float delta) {
        for (int t = 0, count = tableCount; t < count; t++) {   // this system's matching tables
            var table = tables[t];
            int n = table.size();
            if (n == 0) { continue; }                      // churn leaves empty tables: skip them first
            position.attachView(table, table.column(positionId));   // the component's first column: the view takes
            velocity.attachView(table, table.column(velocityId));   // one array per property, once per table
            for (int row = 0; row < n; row++) {
                position.pointAt(row);
                velocity.pointAt(row);
                host.move(position, velocity, delta);      // monomorphic; inlined unless the method is large
            }                                              // nothing to write back: setters wrote the columns
        }
    }
}
```

On a table that tracks a written component, the loop passes the tracked view instead: its setters compare bits
(`Float.floatToRawIntBits`, so `NaN` and `-0.0f` count; identity for references) and stamp the row when the value
changed (section 7.7). Each table also keeps its latest stamp per tracked component, never lower than any row stamp
in it, so a `@Changed` system skips tables nothing touched since its last start. Row moves, spawns, snapshot loads,
adds and writes through stores raise it (`max`), the clamp covers it, and generated loops raise it once per table
(once per chunk for `@Parallel`) from the tracked view's `touched` flag, never once per row. Once the user method is
inlined, each accessor is a plain array access on the view's fields, and C2 can vectorize the loop; a getter that is
never called costs nothing, so a system pays only for the properties it uses
([accessor-components](decisions/accessor-components.md), section 10).

**Failures.** If a system or observer throws, the tick stops starting systems; workers catch the `Throwable` into a
preallocated slot and still leave the tick they joined, so nothing hangs. The command buffers recorded since the last
flush are discarded (component values already written stay written, and anything an earlier `@Flush` applied stays
applied; the structure is always consistent). If an observer throws during a flush (or between ticks), the rounds
already applied stay applied and the rest of the flush is discarded, the in-tick state is reset, and the first throwable
is rethrown on the loop thread with the others suppressed. Calling `tick` from inside a tick (a system or observer
ticking a group or a single system) throws `IllegalStateException`, as does calling `tick` while a query cursor opened
between ticks is still open.

## 5. Module structure

Each module lives in a directory named after its artifact; groupId `be.imgn.ecs`; every module at version
`0.1.0-SNAPSHOT`. See [module-structure](decisions/module-structure.md).

| Artifact | Directory | JPMS module | Contents | Published |
|---|---|---|---|---|
| `ecs-parent` | `ecs/` | — | Aggregator, parent of the modules below, inherits `be.imgn.parent:parent` | yes |
| `ecs-processor` | `ecs/ecs-processor/` | `be.imgn.ecs.processor` | The annotation processor, on the processor path only | yes |
| `ecs` | `ecs/ecs/` | `be.imgn.ecs` | Annotations, `Engine`, `World`, `SystemGroup`, `Commands`, `Store`, `Query`, templates, serialization, the `ChildOf` relationship; `be.imgn.ecs.spi` (exported, for generated code only); internal packages not exported | yes |
| `ecs-testing` | `ecs/ecs-testing/` | `be.imgn.ecs.testing` | Helpers for users testing their systems and components: a test engine builder, AssertJ assertions on worlds and entities | yes |
| `ecs-tests` | `ecs/ecs-tests/` | — | End-to-end tests compiling user code through both processors and running it, and the processor's tests that need the runtime | no |
| `ecs-benchmarks` | `ecs/ecs-benchmarks/` | — | JMH benchmarks, with hand-written baselines | no |

**Dependencies and build order.** `ecs-processor` depends on `gaia-processing` only and names the ecs annotations by
their qualified names, so the runtime never lands on the processor path and the processor never depends on `ecs`. Its
own tests compile sources with gaia-processing-testing, declaring the annotations they need in the test sources; tests
that need the real runtime live in `ecs-tests`. `ecs` depends on `inject` and `gaia-core`, and is compiled with both
`inject-processor` (for its own beans) and `ecs-processor` (for `ChildOf`), so `ecs-processor` comes first in the
reactor; Milestone 1 verified that a reactor module resolves on `annotationProcessorPaths`. `ecs-testing` depends on
`ecs` and AssertJ. Users add `ecs` as a dependency and both `ecs-processor` and `inject-processor` to their processor
path.

## 6. Storage model

Chosen in [archetype-soa-storage](decisions/archetype-soa-storage.md).

- **Archetype tables.** Entities with the same set of components share a table. A table has a `long[]` column of entity
  handles and one **column** per property of each of its data components: a primitive array (`float[]`, `int[]`,
  `long[]`, `double[]`, `boolean[]`, `byte[]`, `short[]`, `char[]`) for primitive properties, and a typed reference
  array (`String[]`, `Sprite[]`) for reference properties. Tags have no column: they only distinguish tables. Tracked
  components add two `int[]` stamp columns, changed and added (section 7.7). Rows are dense: removal swaps the last row
  in, and the entity column says whose record to update.
- **Entity records.** An entity handle is a `long`: a 32-bit index and a 31-bit generation
  ([entity-handles](decisions/entity-handles.md)). Parallel `int[]` arrays indexed by the entity index hold the
  generation, the table id and the row. Generations use 31 bits, so a real handle never has bit 63 set (which marks
  provisional handles, section
  7.3); an index whose generation would pass 2^31 − 1 is retired instead of recycled. Freed indices are recycled from
  an `int[]` stack; the generation increment makes stale handles detectable.
- **Moving between tables.** Adding or removing a component moves the entity's row to another table: one
  `System.arraycopy` of one element per shared column, which works for any array type without per-type dispatch.
  Table transitions (`table + component → table`) are cached in per-table int maps, so a repeated transition costs no
  lookup.
- **Matching.** Each generated system keeps the array of tables matching its aspect. When a table is created (a new
  combination of components, which happens only on a structural change), it is tested against every system's aspect
  once, with bit sets of component ids; systems never re-match on `tick`. Template tables (section 7.12) are never
  matched.
- **Capacity.** Arrays grow by doubling and never shrink on their own; `World.trim()` shrinks column capacities on
  request between ticks, but never drops a table, so the match arrays of systems and the target tables of templates stay
  valid. In
  steady state (stable or recycled entity counts) no array is allocated.

Why this layout: per-entity systems are the dominant cost of a game loop, and they read a few properties of a few
components for every entity of a set. Archetype SoA tables turn that into linear scans of primitive arrays: the bytes
fetched
are the properties of the components the systems take, the hardware prefetcher sees sequential streams, and the JIT can
hoist bounds
checks. Sparse sets make structural changes cheaper but put an indirection in every multi-component iteration; arrays
of component objects add a header and a pointer chase per component, and their locality depends on the garbage
collector. Structural changes, which are rarer than iterations, pay instead.

## 7. Features

Every required feature, how it fits the model, and where it lives.

### 7.1 Systems that can be activated and deactivated at runtime

`engine.system(Movement.class, "move")` returns the `SystemHandle<Movement>` of one system, directly from the engine,
whatever its group ([unified-system-handles](decisions/unified-system-handles.md)). System method names are unique
within a class (the processor rejects duplicates, overloads included), and a system belongs to one group or is
standalone, so host class and method name identify it. Handles are requested once, at setup. A `SystemHandle<H>`
offers:

- `activate()`, `deactivate()`, `isActive()`;
- `H bean()`, the host instance the system runs on: the one inject created for the engine (the application-wide
  instance when the host is a `@Singleton`);
- `Optional<SystemGroup> group()`, empty for a standalone system;
- `tick(float delta)`, the system's own tick (below), grouped or standalone.

`SystemHandle<H>` is a sealed interface implemented by one final class in an internal package of `be.imgn.ecs`. The
engine indexes untyped entries; a lookup checks the requested class against the entry's host and returns a typed view
holding `host.cast(entry.bean())`, built at setup, so no unchecked cast is needed. A lookup that finds no system
throws; `engine.hasSystem(host, method)` tests first (section 7.18).

Not to be confused with `engine.systems(Update.class)`, which takes a group annotation and returns the `SystemGroup`
to tick. `SystemGroup.host(Movement.class)`, deliberately scoped to one group, returns a `HostHandle<Movement>`
toggling all of a host's systems in that group, with the same `bean()`. `SystemHandle` and `HostHandle` share the
sealed supertype `Activatable` (`activate()`, `deactivate()`, `isActive()`), which `commands.activate` and
`commands.deactivate` take.

**A system's own tick.** `handle.tick(delta)` is a tick of its own, with a group of one system: it runs the system
once (an interval system zero times or once), on the workers if it is `@Parallel`, then applies the commands it
recorded and dispatches their observers, with the failure semantics of section 4.3. It is the only way to run a
standalone system; a grouped system can run this way too, outside its group's tick, where its phase and ordering
constraints have nothing to order. A provider ticked this way updates its value; a consumer reads the value most
recently provided. An interval system keeps one accumulator, fed by every tick that reaches it. Like a group's tick,
it is called from the loop thread, never from inside another tick, and does nothing while the system is inactive. A
standalone system takes no `@Before`, `@After` or `@Flush`, and ordering constraints cannot name it; the processor
rejects these, and a method carrying `@Standalone` with a group or phase annotation.

A deactivated system is skipped by the scheduler (one boolean read per system per tick); the schedule is not rebuilt.
Toggling is immediate between ticks. While any tick of the engine runs (a group's or one system's), handles
throw on `activate()` and `deactivate()`; systems toggle through `commands.activate(handle)` and
`commands.deactivate(handle)`, applied at the flush of the tick that recorded them (its end, or an earlier `@Flush`),
whatever group the target belongs to, if any. A system deactivated mid-tick therefore still runs in that tick if it
had not run yet. An interval system's accumulator does not grow while it is inactive
([system-kinds](decisions/system-kinds.md)).

`engine.systems(X.class)` returns the group of every system annotated `X` or one of its phases. The engine cannot
tell, without reflection, whether an annotation no system uses is a group whose systems were all excluded or a
mistake, so such a key returns an empty group; `EngineConfig` can require named groups to be non-empty, failing at
engine build. `engine.systems(Standalone.class)` and `engine.systems(PreUpdate.class)` (a phase) throw
`IllegalArgumentException`: standalone systems form no group, and a phase is part of its group's tick.

### 7.2 Cache-friendly component storage

Section 6. A system touches only the columns of the properties it uses: a view takes every column array of its
component once per table, then each accessor reads or writes one array, so a wide component read partially costs its
used columns (the spike's W2 workload). The benchmarks track the cost per property.

### 7.3 Safe structural changes

The rule: while anything iterates, the world's structure is frozen, and structural changes are buffered
([deferred-commands](decisions/deferred-commands.md)).

- **Recording.** `Commands` buffers (create, destroy, add, remove, spawn from a template, activate or deactivate a
  system) are preallocated and laid out like tables: per component, one typed array per property, plus `int`/`long`
  arrays for the operations. Adds go through the typed store, with no dispatch: `positions.add(commands, entity)`
  records the add and returns a view on its buffered values, which start at the defaults (`positions.add(commands,
  entity).x(3)`); `enemies.add(commands, entity)` adds a tag. Recording is structural, not a write of the component's
  columns, so a `@Read Store<C>` records adds and removes too (its recorded add returns a writable view on the
  buffer), and recording never counts as access for scheduling; a store handed to a system records only into that
  system's buffer. Adding a component the entity already has (at that point of the flush, or between ticks) replaces
  its value in place, without a table move, with the added one: the component's defaults, then what was set through
  the view (not the previous values); it stamps `changed` (section 7.7) and is not an add event (section 7.8). Adding
  a tag it already has does nothing.
- **Applying.** The flush walks the operations in order; an add or spawn is a row move plus one `System.arraycopy`
  per property column from the buffer's column, which needs no per-type code, so applying a buffer has no per-entity
  dispatch.
- **Provisional handles.** `commands.create()` returns a provisional handle: bit 63 set, then the buffer's id and a
  sequence number, so it is unique across the buffers of a flush and never equal to a real handle (real generations stay
  below 2^31). It can be used, including as a value, in any buffer of the same flush that is applied after the one that
  created it, or later in that same buffer; any other use throws at the flush (one compare per handle): at the flush,
  provisional handles in `@EntityRef` columns of recorded values (such as the target of `children.add(commands, child,
  commands.create())`) are remapped to the real handles, created in buffer order, so handles are deterministic even with
  workers. `Store` and `World` reject provisional handles (a one-bit test), and so do the `@EntityRef` setters of views
  on live rows, so a provisional handle never reaches a table; keeping one past the flush is invalid.
- **During a tick.** Tables neither gain nor lose rows, so no iteration can be corrupted. Systems record into their
  own buffers (one per chunk for `@Parallel` systems). Buffers are applied at the end of the tick (of the group, or a
  system's own tick), in system
  order, then in record order, chunk buffers in chunk order. A system annotated `@Flush` has everything recorded so
  far applied right after it, as a barrier in the schedule. A structural call on `World` during a tick throws
  `IllegalStateException`.
- **Between ticks.** `World` changes, and the immediate adds and removes of stores the world owns, are immediate,
  except while a query cursor is open (section 7.5): then structural calls throw, and code that must change the
  structure while iterating records into `world.commands()`, which is applied when the last open cursor closes. Stores
  handed to systems have no immediate adds or removes (`IllegalStateException`): between ticks, code changes the world
  through `World` and `world.store(...)`.
- **Values.** Writing component values (`positions.get(entity).x(3)`) is not structural and is immediate; it counts
  as write access for scheduling. Views and stores write the columns directly, so a system writing the current
  entity's component through both its parameter and a store sees one consistent value.

### 7.4 Aspect definitions for entity filtering

An aspect is a set of required (`all`), excluded (`none`) and alternative (`any`) components. The parameters of a
system contribute to `all` (except `@Nullable` ones); method annotations add the rest:

```java
@Update
@With(Enemy.class)                // required, but not a parameter (tags, or data the system does not need)
@Without(Frozen.class)
@WithAny({Burning.class, Poisoned.class})
void hurt(Health health) { ... }
```

Reusable aspects are annotations marked `@AspectAnnotation` (not `@Aspect`, which would clash with the `Aspect` value
type of `world.query`, [aspect-annotation-name](decisions/aspect-annotation-name.md)):

```java
@AspectAnnotation(with = Enemy.class, without = {Frozen.class, Dead.class})
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface ActiveEnemy {}

@Update
@ActiveEnemy
void think(Brain brain, @Read Position position) { ... }
```

`@With`, `@Without`, `@WithAny`, aspect annotations, `@Changed` and `@Added` are allowed on system methods, observer
methods and `Query` parameters. At engine build, an aspect becomes three bit sets of component ids; matching tests a
table once. Aspect-only components count as reads for scheduling.

### 7.5 Querying

A `Query` iterates the entities matching an aspect. It is built once and reused: as a system parameter with aspect
annotations on it, or between ticks with `world.query(Aspect.with(...).without(...))`. It offers `count()`,
`contains(entity)` and cursors; component values are reached through typed stores, so every call site is monomorphic:

```java
public final class Combat {
    @Update
    @After(Movement.class)
    void collide(@Read Position position, @Read Hitbox hitbox, @EntityId long entity,
                 @ActiveEnemy @With({Position.class, Health.class}) Query enemies,
                 @Read Store<Position> positions, Store<Health> healths) {
        for (var cursor = enemies.cursor(); cursor.next(); ) {    // the query's own cursor, reused
            var other = positions.get(cursor);                     // the store's view, on the cursor's row
            if (hits(position, hitbox, other)) {
                var health = healths.get(cursor.entity());         // random access by handle
                health.points(health.points() - 1);                // written at once
            }
        }
    }
}
```

`Store.get` on an entity that lacks the component throws `IllegalArgumentException`; `has` checks first. A store
re-points its own views at every call, so the view one `get` returns is valid until the next call on that store or,
between ticks, the next structural change; a view from a store the world owns (or from `World.add`) is valid at most
until the next tick starts. Keeping a view longer is a documented misuse, unchecked on the hot path. Code comparing two
entities of one store (a pairwise loop) reads the properties it needs into locals first. `query.cursor()`
hands out a cursor from a small preallocated pool owned by the query (one pool per worker for `@Parallel` systems, which
get their own `Query` instances); a cursor returns to the pool when `next()` returns `false`, when it is closed, or, in
a system, when the user method returns (the generated loop resets each `Query` parameter's pool after every call, one
`int` store, so a `break` leaks nothing), so nested loops over the same query (pairwise checks) work without allocation,
up to the pool depth (configurable, failing fast beyond it). Code between ticks can also keep dedicated cursors from
`query.newCursor()`. A `Query` parameter is read-only: its components count as reads, and writes go through a `Store`
parameter, which declares its access like a component parameter (`@Read Store<C>` reads, `Store<C>` writes). Between
ticks, a cursor freezes the world's structure while it is open, until `next()` returns `false` or `close()` is called;
cursors are `AutoCloseable`, and code that leaves a loop early closes the cursor (try-with-resources). Queries and
stores do random access by entity, so they are slower than systems: they are for cross-set and occasional access,
systems for bulk work.

Inside systems, stores and queries come only from parameters, so the scheduler sees every access and stores stamp
the system's start value. Stores and queries obtained from `World` (`world.store`, `world.query`) throw when used
during a tick (a flag check on those instances, not on the generated loops), and so do `world.store(...)`,
`world.query(...)`, `world.commands()` and `world.template()` themselves.

### 7.6 Several system types

Section 3.2: per-entity systems, no-entity systems and interval systems, distinguished by the signature and
`@Interval`. Within one tick, each system runs once (an interval system zero times or once). Each kind can be grouped
or standalone (section 7.1).

### 7.7 Change detection

Opt-in per use ([change-detection](decisions/change-detection.md)). A system annotated `@Changed(Position.class)`
sees only entities whose `Position` changed since that system last ran; `@Added(Position.class)`, entities that
gained `Position` since then. Both imply `@With(Position.class)` and count as reads of `Position` for scheduling. A
query can carry the same annotations.

- **Stamps.** A tracked component has two `int[]` columns per table, `changed` and `added`, one stamp per row (per
  component, not per property), moved with the row.
- **Counter.** The world's change counter advances when a system starts (atomically, so systems starting concurrently
  get distinct values), at every flush, and at the end of every tick, of a group or of one system, completed or failed;
  an observer batch advances it after its batch, even when the batch throws. A system's writes stamp the value it
  started with; writes outside systems (between ticks, at flushes, by observers' flush) stamp the current value. Because
  the counter advances at the end of every tick, a change made between ticks is always newer than the start of every
  system that already ran.
- **Seeing changes.** A system sees rows stamped after its previous start and before its current one
  (`since < stamp < start`), so it never sees its own writes, even within a run. On its first run, it sees every
  existing row as changed and added. A query built with `world.query` sees changes in passes: a pass starts when a
  cursor opens while none of that query's cursors is open, and sees rows stamped after the previous pass started and
  before this one; building the query advances the counter, so its first pass sees earlier writes. Within one
  `@Changed({A, B})` or `@Added({A, B})`, an entity passes when any listed component changed (or was added), as with
  `@WithAny`; separate annotations must all pass.
- **Who stamps.** A tracked view's setter stamps `changed` when the new value's bits differ from the old. Stores stamp
  the value they carry: the engine gives each system and observer its own store instances, which carry its start value
  and hand out writable views only during its run (outside it, `get` returns the read view, whose setters throw
  `UnsupportedOperationException`), and `world.store(...)` returns stores that stamp the current value, for code
  outside systems. The tracked views of stores and observers reach rows in any order, so their setters also raise the
  table's latest stamp on each change; generated loops raise it once per table. Adds stamp `added` and `changed`; a
  replacing add (section 7.3) stamps `changed`.
- **Wrap-around.** Stamps are compared with wrap-around arithmetic. When the counter has advanced 2^30 steps since the
  last clamp, the next single-threaded check point (the start of a `tick`, of a `world.query` pass, or of a
  between-ticks round) first clamps stamps and the last-start values of systems, queries and observers older than 2^29
  steps (a pass over the stamp
  columns, once every 2^30 steps, allocation-free), so an old stamp never reads as new.
- **Cost.** Tracking is enabled for exactly the components that some system or query observes: at engine build for
  systems, and by a query built later when it is built (a setup-time operation that allocates the stamp columns; the
  query sees changes from then on). Tables without stamp columns run the stamp-free loop variant.

Each system remembers its own last start, so change detection holds across groups ticked at different rates or
skipped.

### 7.8 Lifecycle events and observers

Observers are annotated methods of host classes, with the same parameter model as systems
([batched-observers](decisions/batched-observers.md)):

```java
@OnAdd
void spawned(Health health, @EntityId long entity) { ... }            // when an entity gains Health

@OnRemove
void lost(@Read Health health, @EntityId long entity, Commands commands) { ... }

@OnDestroy
void died(@Read Position position, @EntityId long entity) { ... }     // entities with a Position being destroyed

@OnCreate
void created(@EntityId long entity) { ... }
```

`@OnAdd` and `@OnRemove` observe their first component parameter (or the component named in the annotation); the
other components and aspect annotations filter the entities. Parameters of removal observers (`@OnRemove`,
`@OnDestroy`) must be `@Read`: the values are gone.

**Semantics.** Changes are applied in rounds: a round applies one buffer (or one `World` call between ticks) in record
order, then dispatches the events of that round.

- *Removal events* capture what they need at the moment of the change, before the row moves: the entity handle, the
  entity's table (for the filter), and the values of the components their observers read, copied into preallocated
  columnar side buffers laid out like tables. Removal observers iterate these side buffers, so they see the values
  as they were, and their filters are evaluated against the entity's components at the moment of the change.
- *Add and create events* record entity handles. They are dispatched after the round, against the current state:
  rows are resolved through the entity records then, and entities that no longer match (destroyed, or the component
  removed again in the same round) are skipped. Within one round, an add followed by a removal of the same component
  fires only the removal observers; a removal followed by an add fires both, removal first. Destroying an entity fires
  the `@OnRemove` observers of each of
  its components, then `@OnDestroy`.
- *Dispatch* is batched: one call to the observer's generated batch method per observer per round and event, which
  loops over the recorded entities with views and calls the user method directly; never one virtual call per
  entity. Observers of one event run in host binary name order, then declaration order.
- *Timing.* Between ticks, observers run before the `World` call returns, except for adds that return a view (an
  immediate add through `World` or a world-owned store): their round's events are dispatched when the next call on the
  world, one of its stores or queries, or the next tick begins, so observers see the values set through the view, and
  the view is not moved under the caller by the observers' own changes. During a tick, they run at the flush.
  Their own structural changes go through `Commands` and are applied as further rounds of the same flush (between
  ticks, before the triggering `World` call returns), until none is left; a bound on the number of rounds fails fast
  on livelock. A structural `World` call made from an observer throws, between ticks too: observers use `Commands`.
- *Scope.* Observers take the parameters systems take except `@Delta` (there is no delta), and are always active (a
  host gates them itself). They are registered when the engine is built: changes made to the `World` before that
  (for example from a host's `@PostConstruct`) fire no observers, and tracking starts at engine build. Hooks around
  ticks are not provided: the user's loop already runs code before and after each `tick`.

### 7.9 Scheduling and ordering control

`@Before` and `@After` name a host class, meaning all its systems in the same group and phase
(`@After(Movement.class)`), or one precise system, in any phase of the group, with the `method` element
(`@Before(value = Effects.class, method = "explode")`)
([system-ordering](decisions/system-ordering.md)). Without a class, `@Before(method = "collide")` names a system of
the declaring class, overriding declaration order there. Both are repeatable, one target each. A constraint relates
systems of the same group: the processor rejects a `method` that names no system of that class, a system of another
group, or a standalone system; a host-level constraint whose class has no system in the group and phase or is the
declaring class itself (its message points to `method = ...` for systems in other phases); a system naming itself;
and an annotation with neither a class nor a method. Engine build
checks again, since the target may have been recompiled separately. To read a target's group from its class file,
group, phase, value and aspect annotations must survive compilation: the processor rejects `@Retention(SOURCE)` on them
(the default, `CLASS`, suffices). Generated code records each target by its binary name, never by a class literal,
so a target missing at engine build, because its host was excluded by a condition or a filter or its module is
absent from the path, leaves the constraint without effect: excluding a feature never breaks the systems that order
themselves around it.

**Phases** ([group-phases](decisions/group-phases.md)). A phase annotation carries `@PhaseAnnotation(group = ...,
before = ...)` or `after = ...` (arrays, at least one entry), naming the group annotation, which is the main phase,
or other phases of the same group. The phases of a group are ordered by these relations; every system of an earlier
phase comes before every system of a later one, which `@Before`/`@After` between systems of different phases may
restate but not contradict (a cycle). Phases that no relation orders against each other, such as two phases both
declared before `@Update`, impose nothing between their systems. A phase is not a flush: commands still apply at the
end of the tick or at a `@Flush` system. The processor rejects phase cycles and a phase naming another group's phase;
engine build checks again from the phase descriptors (section 4.1), which also let it order phases no system uses and
reject a phase passed to `engine.systems(...)`.

**Providers before consumers.** Within a group, a provider of a value is implicitly ordered before every system that
takes the value (section 7.19); a consumer placed in an earlier phase than its provider is therefore a cycle, reported
at engine build.

**The defined order** is a topological sort of the group's constraint edges (explicit, phase and provider constraints)
that, among the systems ready to run next, always picks the lowest (host binary name, declaration index); the graph's
phase entry and exit nodes (section 7.11) carry no key and are released as soon as they are ready; a `@Flush` system is
sorted by its own key like any system, and its barrier edges follow from the resulting order. Declaration order and
class names are only this tie-break, so systems of different classes can interleave when constraints say so. There are
no numeric priorities: numbers chosen independently in separately built modules collide and drift. A cycle is a compile
error within one compilation and an engine-build error across modules, naming the cycle. Section 7.11 explains how
parallel execution keeps the order's semantics.

### 7.10 Entity relationships

A relationship is a component marked `@Relation` whose one `@EntityRef` property holds the target entity, as a getter
without a setter
([relationships](decisions/relationships.md)):

```java
@Component
@Relation(onTargetDestroyed = OnTargetDestroyed.DESTROY_SOURCE)
public interface ChildOf {
    @EntityRef
    long parent();                 // the target: read-only, set when the relationship is added
}
```

The world keeps a reverse index (target → sources) for each relationship component, as an intrusive doubly linked
list threaded through per-entity `int[]` arrays (first source per target, next and previous per source), so updates
are O(1) and churn allocates nothing. It applies the policy (`REMOVE` the relationship, `DESTROY_SOURCE`, or `NONE`)
when a target is destroyed; whatever the policy, destroying a target unlinks its list, and `firstSource` checks the
target's generation, so a recycled index never inherits old sources. The store of a relationship component is a
`RelationStore<C>` (a system parameter, or `world.relationStore(C.class)` between ticks), which walks the index
without cursors, so walks nest and recurse freely:

```java
void visit(long node, RelationStore<ChildOf> children) {
    for (long child = children.firstSource(node); child != 0L; child = children.nextSource(child)) {
        visit(child, children);
    }
}
```

The target has no setter, since changing it in place would bypass the index: `RelationStore.add(commands, source,
target)` (or its immediate form between ticks) sets it and returns the view for any other property, and re-targeting is
structural (adding the relationship again). Adds without a target reject relationship components: `world.add(entity,
ChildOf.class)` throws `IllegalArgumentException`, and a `RelationStore`'s inherited target-less adds throw
`UnsupportedOperationException`. Templates reject relationship components for the same reason. `ChildOf` ships with
`ecs` as the hierarchy relationship. An entity has at most one instance of a relationship component (no multi-target
pairs), which keeps relationships ordinary components in ordinary tables.

### 7.11 Parallelism

**Access.** Each system declares its access from its signature: component parameters and `Store<C>` are writes unless
`@Read`; aspect-only, `@Changed`, `@Added` and `Query` components are reads; `Commands` never conflicts (buffers are per
system, and per chunk for `@Parallel` systems). State outside components (injected services) is invisible to the engine,
so a system declares it as a resource: `@Reads(ScoreBoard.class)` or `@Writes(ScoreBoard.class)`, with any class as the
resource key. A no-entity system is exclusive (it conflicts with every system) unless it declares its access with
`@Reads`/`@Writes` on components or resources. Two systems of the same host always conflict, since they share host
state. A provider writes its value and a consumer reads it, as a resource keyed by the value annotation; this implicit
access does not count as declared access, so a provider stays exclusive unless it declares its access.

**Between systems: the graph.** At engine build, every group becomes a graph whose nodes are its systems. It has an
edge for every ordering constraint (section 7.9: explicit, phase and provider constraints), and one from each system
to every later system it conflicts with, later meaning in the defined order. Both kinds of edges follow that order,
so the graph is acyclic by construction, and it is reduced transitively to keep the per-tick work small. Two systems
with no path between them neither conflict nor are ordered: they are the ones that can run at the same time. A
`@Flush` system is a barrier node, with an edge from every earlier system and to every later one. Each phase has an
empty entry node and an empty exit node: entry → each of its systems → exit, and exit(P) → entry(Q) for every
relation "P before Q". An empty phase thus still orders the phases around it, unordered sibling phases stay
unordered, and phase order costs edges proportional to the systems, not to their pairs.

**Switching parallelism on** ([worker-threads](decisions/worker-threads.md)). Parallelism of both kinds exists only
when the user provides a `ThreadFactory`: `EngineConfig.workers(threadFactory)` (worker count
`availableProcessors() - 1` by default, the loop thread being the last) or `EngineConfig.workers(threadFactory,
count)`. Providing it is where the user accepts the contract below. Without it, the engine creates no thread and runs
every group and every `@Parallel` system on the loop thread. With it, every group runs its graph on the workers
unless declared `@GroupingAnnotation(parallel = false)`, as the shipped `@Render` is; `EngineConfig.parallel(group,
boolean)` overrides a declaration, for shipped groups especially.

**Running the graph.** A parallel group runs its graph on the workers: each node has a predecessor count in an
`AtomicIntegerArray`, reset each tick from a preallocated `int[]`; a system that finishes decrements its successors'
counts, and the ones that reach zero go to the ready queue. Each node enters it once per tick, so the queue is an
`AtomicIntegerArray` sized to the node count (systems and barrier nodes), with an atomic tail that producers claim slots
from and an atomic head that workers advance only over published slots (spinning, then parking, while none is): no lock
and no allocation. A counter of remaining nodes ends the tick, and a tick waits only for the workers that joined it
(Milestone 11 specifies the protocol). An empty barrier node completes inline, on the thread that brought its count to
zero, without passing through the queue. An inactive system, or an interval system that does not fire, completes at once
and releases its successors. Other groups run the defined order, which is a topological order of the same graph, one
system after the other on the loop thread. The contract: systems share mutable state only through components and
declared resources. Under it, the result equals sequential execution in the defined order. Explicit constraints are
edges even between systems that do not conflict, so they also order state the engine cannot see.

**Inside a system.** A per-entity system annotated `@Parallel` has its matching rows split into chunks across the
workers, in any group (opting a group in only concerns running different systems concurrently). The host method is then
called concurrently, so the host must be thread-safe for that method; each worker uses its own instance of the generated
system class, with its own views and stores, and records into one command buffer per chunk. Chunks could touch the
same other entities, so the processor rejects, on a `@Parallel` system, writable `Store` parameters and `@Read Store`
parameters of components the system writes; writes to other entities go through `Commands`. Chunk boundaries are fixed
per tick and command buffers are merged in chunk order, so the result is deterministic. Without worker threads, a
`@Parallel` system runs on the loop thread in one chunk.

**False sharing.** Per-worker state is written for every entity, so it must not share cache lines between workers.
Each worker allocates its system instances, views and buffers itself, on its own thread, at engine build, so they
come from separate thread-local allocation buffers; per-worker bookkeeping that the runtime owns (buffer cursors,
barrier slots) is padded to 128 bytes. A copying collector may later move objects next to each other; the parallel
scaling benchmark of the milestone that delivers parallelism detects that, and a remedy (re-allocating per-worker
state after a full GC, or views padded by generated fields) is chosen there if
needed. `@Contended` is not used: it requires `-XX:-RestrictContended` outside the JDK.

**Workers.** Created at engine build by the user's `ThreadFactory`, and stopped by the engine's `@PreDestroy` (or
`Engine.close()`); the loop thread takes part. They must be platform threads: spin-then-park hand-off and per-worker
allocation locality assume a dedicated carrier, so engine build rejects a virtual thread (`Thread.isVirtual()`). Whether
they are daemons is the factory's choice. The engine never uses an `Executor`: submitting tasks to one allocates per
tick in common implementations (`ForkJoinPool` wraps each task, a `LinkedBlockingQueue` allocates a node), and
long-lived workers keep steady state allocation-free. Hand-off uses a preallocated, reusable barrier built on volatile
or atomic state (not `CountDownLatch`, which cannot be reset), with a short spin before parking, so every hand-off has a
happens-before edge and no task object is allocated per tick. Failures are collected as described in section 4.3. See
[scheduling](decisions/scheduling.md).

### 7.12 Entity templates

A `Template` is an immutable blueprint built at setup from component values, possibly extending another template
([templates](decisions/templates.md)):

```java
var goblin = world.template()
        .with(Position.class)                               // the defaults
        .with(Health.class, health -> health.points(30))   // values set through a view, once, at setup
        .with(Enemy.class)                                  // a tag
        .build();
var archer = goblin.derive().with(Bow.class, bow -> bow.damage(5)).build();

long entity = world.spawn(archer);       // or commands.spawn(archer) during a tick
```

A template stores its values in a private one-row table of its target archetype, which systems and queries never
match. Spawning resolves the target table once (cached in the template) and inserts a row with one array copy per
column: no transition lookups and no allocation. Templates can be serialized (section 7.14).

**Per-spawn values.** A template holds defaults; values that differ per entity are written right after the spawn by
adding the component again, which replaces it in place (section 7.3): the replacement starts from the component's
defaults, not from the template's values, so a recipe sets every property it cares about. A template's reference
values are shared by every spawn, like defaults. In a derived template, `with(C, consumer)` on a component of the base
starts from the base's values. A named, parameterized recipe is a plain
method of an injected class; the calling system passes its stores, so the scheduler sees every access:

```java
public final class Enemies {
    private final Template goblin;

    @Inject
    public Enemies(World world) {
        goblin = world.template()
                .with(Position.class)        // a default, replaced at each spawn
                .with(Health.class, health -> health.points(30))
                .with(Enemy.class)
                .build();
    }

    /** Spawns a goblin at (x, y). */
    public long goblin(Commands commands, Store<Position> positions, float x, float y) {
        long entity = commands.spawn(goblin);
        var position = positions.add(commands, entity);   // the goblin already has a Position: replaced in place
        position.x(x);
        position.y(y);
        return entity;
    }
}

public final class Waves {
    private final Enemies enemies;

    @Inject
    public Waves(Enemies enemies) {
        this.enemies = enemies;
    }

    @Update
    @Interval(5f)
    void spawnWave(Commands commands, Store<Position> positions) {
        for (int i = 0; i < 10; i++) {
            enemies.goblin(commands, positions, i * 2f, 0f);
        }
    }
}
```

Each goblin costs one row insertion and one value write at the flush: no allocation, no lookup by class, no virtual
call. Between ticks, the same recipe uses `world.spawn(goblin)` and a store from `world.store(...)`. Entity factories
built from lambdas (`e -> e.set(...)`) are not provided: a capturing lambda per spawn allocates, the engine would call
every factory through one megamorphic interface call site per entity, and each `set` would move the entity to another
table ([templates](decisions/templates.md)).

### 7.13 Tag components

A `@Component` interface without properties is a tag. It has no columns, never appears as a component
parameter (the processor rejects that), and is used in aspects (`@With(Enemy.class)`), through its store
(`Store<Enemy>` parameters are legal: `enemies.add(commands, entity)`, `enemies.has(entity)`), with
`world.add(entity, Enemy.class)` between ticks, and in templates. Adding or removing a tag moves the entity between
tables like any component.

### 7.14 Serialization

([serialization](decisions/serialization.md)) The processor generates a binary codec per component (one read or
write per property, in declaration order), and the runtime writes and reads world snapshots: the component catalogue
(stable names, property names and types), the entities with their generations, and the tables column by column.

- **Property types.** A serialized component's properties are primitives, `String`, enums (written by name) or `long`
  entity references marked `@EntityRef`. Any other reference property must be marked `@NotSerialized` on its getter
  (Java's `transient` applies only to fields), or the component marked
  `@Component(serialized = false)`; otherwise the processor reports an error. User codecs for other types are not
  provided. A load rejects `null` in a property that is not `@Nullable` (it may have been when the snapshot was
  written).
- **Evolution.** On load, properties are matched by name: a property missing from the snapshot gets the component's
  default, a property missing from the interface is skipped, and a property whose type changed is an error unless it is
  a widening primitive conversion.
- **Entities.** `@EntityRef` properties are remapped on load into a non-empty world.
- **I/O.** Serialization is not on the hot path; it streams through `java.io.DataOutput`/`DataInput`.

### 7.15 Parallelism inside a system and between independent systems

Section 7.11.

### 7.16 Low allocation and low garbage pressure

Covered by construction: reusable views instead of per-entity objects, values set through views rather than passed as
instances, preallocated columnar command buffers whose values are set in place through views, growable arrays that keep
their capacity, reusable cursors and handles, batched observers with preallocated side buffers, intrusive relationship
lists, preallocated worker coordination, no lambdas or iterators on the hot path, and no boxing (generated code is
specialized per property type). Every milestone's benchmarks assert zero allocation per tick in steady state (section
8).

### 7.17 Dependency injection through inject

Section 4: hosts are inject beans and can receive any dependency; the engine is itself a `@Singleton` bean built from
`@IntoSet` contributions, configured through an overridable `EngineConfig` binding; `World` is injectable directly and
`Engine` through `Provider<Engine>`. A host can be a `@Singleton` shared with the rest of the application, or unscoped
and owned by the engine. Tests replace dependencies with `Injector.builder()` overrides, and `ecs-testing` wraps that.
See [inject-wiring](decisions/inject-wiring.md).

### 7.18 Modularity

- **Separate compilation.** Components, systems and groups can live in different Maven modules and JPMS modules: each
  module is processed on its own, its descriptors and contributions are found by inject at runtime, and component ids
  are assigned when the `World` is built, never at compile time. Each descriptor exposes a hash of its property layout,
  and each generated system and observer class carries the hashes it was compiled against; building the engine fails
  with a clear message
  when a component module was recompiled with a different layout but its users were not.
- **Several engines.** One injector holds one engine (they are singletons). A process that needs several worlds (rooms
  of a server, a client and a server in one JVM) creates one injector per engine; `ecs-testing` does the same per
  test.
- **Module path.** No reflection and no opened packages; generated providers are registered with inject's
  `register-factories` Maven goal or by hand.
- **Composing an engine.** A feature (a set of hosts, say networking or debug overlays) is included by putting its
  module on the path and excluded with inject conditions on its hosts, which the generated contributions inherit, or
  with `EngineConfig` filters by group or host class (standalone systems, having no group, by host class only). A
  headless server simply never ticks or builds the render group. Loop code that ticks a standalone system of an
  optional feature tests `engine.hasSystem(host, method)` first, since the lookups throw for an excluded system.

### 7.19 Provided values

Requested by the owner at the vision gate ([provided-values](decisions/provided-values.md)); section 3.2 shows the
declaration, a provider and a consumer.

- **Declaration.** A value annotation is marked `@ValueAnnotation(T.class)` (element `Class<?> value()`), where `T` is
  a primitive type or a non-generic reference type other than a component, `Store`, `Query`, `World` or `Commands`,
  and targets methods and parameters. It must not have `SOURCE` retention, so providers and consumers in other
  modules see its type; its descriptor (section 4.1) carries the type to engine build.
- **Providers.** A provider is a no-entity system, grouped (in any phase) or standalone, interval or not, annotated
  with the value annotation and returning exactly `T`. Each value has exactly one provider in an engine, checked at
  engine build, so alternative providers under mutually exclusive inject conditions (headless or graphical) work;
  two unconditional providers in one compilation are a compile error. Each run stores the returned value. The
  processor rejects a value annotation on a method that is not a no-entity system (observers included), a non-void
  system without a value annotation, and a provider that takes its own value. A provider of a reference value may
  return `@Nullable T`; engine build then rejects every consumer whose parameter is not `@Nullable`.
- **Consumers.** Systems and observers take the value as a parameter `@V T` (exactly `T`). A consumer reads the slot
  once per run (an observer once per batch) into a local, and passes it to every call. A consumer whose value has no
  provider in the engine, its host excluded for example, fails engine build, naming the value.
- **Order.** Within a group, the provider runs before every consumer (section 7.9). Elsewhere, a consumer reads the
  value most recently provided: from an earlier group tick, from another group, or from a system's own tick.
- **Initial value.** Until the first provision, the slot holds the type's default (`0`, `false`, `null`). A
  reference-typed parameter is non-null unless declared `@Nullable`, so a non-`@Nullable` consumer that runs before
  the first provision throws `IllegalStateException` (one check per run, not per entity).
- **Storage.** One slot per value, held by the value's descriptor (a `@Singleton` bean) and created at engine build
  (section 4.2): `FloatValue`, `IntValue` and
  the other primitive kinds, or `ObjectValue<T>`, all final classes of `be.imgn.ecs.spi`. Generated systems receive
  their slots at construction, so a provision is one field store and a read one field load, monomorphic and without
  boxing; no `Provider<Float>` or other wrapper is involved. A reference value is stored as is, not copied.
- **Visibility.** In a parallel group, the graph edge from provider to consumer passes through the scheduler's atomic
  counters, which give the happens-before edge. Across ticks, the hand-off to the workers at the start of a tick and
  the barrier at its end order every write of one tick before every read of the next, whichever threads run them.
- **Scope.** Values are transient: they persist until the next provision, but are not change-tracked, not
  observed, and not part of snapshots (section 7.14).

## 8. Performance principles

1. **No allocation in steady state** on anything reachable from `tick`, checked exactly
   ([benchmark-gates](decisions/benchmark-gates.md), decided by the owner): `ZeroAllocationTest` in `ecs-tests` and
   `BenchmarkAllocationTest` in `ecs-benchmarks` read the allocated bytes of the loop thread and of every worker over
   N ticks (or benchmark operations, with entity churn where the benchmark has it) after a warm-up and expect zero.
   JMH's `gc.alloc.rate.norm` is reported, not gated: its profiler counts every thread of the JVM, JMH's own
   included, so it cannot resolve zero for slow operations. The same holds for `World`, `Store` and
   `world.commands()` operations between ticks: loop code that creates and destroys entities every frame allocates
   nothing in steady state, and should use typed stores rather than the generic `world.add(entity, Class)`, which
   looks the component up by class.
2. **No reflection, boxing or lambdas on the hot path**; generated code is specialized per type.
3. **No per-entity virtual dispatch.** One virtual call per system per tick (scheduler → generated system) and per
   observer per round; one monomorphic call per entity (generated loop → user method), usually inlined; the accessor
   calls inside it, once it is inlined into the generated loop, see one view class per call site (two where tracked and
   untracked tables alternate; user code shared by several systems and not inlined may see up to three), so C2 inlines
   them behind a type guard; typed stores keep user call sites monomorphic; command buffers are applied with
   type-agnostic array copies.
4. **Loop-invariant decisions outside the loop.** Column lookups once per table, when the views are attached; one
   loop body per system; per-table flags and view choices as locals, never relying on the JIT trusting instance
   `final` fields.
5. **Two baselines per benchmark** ([benchmark-gates](decisions/benchmark-gates.md)): an idiomatic hand-written SoA loop
   over the same arrays, and a hand-written loop with the same view structure (the accessor baseline). Acceptance ratios
   are set against the accessor baseline, which isolates what the library adds; the ratio to the idiomatic loop is
   reported as the cost of the component model, separately for vectorizing hardware (x86-64 with AVX2 or wider) whenever
   such a machine is measured. Parallel features add a scaling benchmark (speed-up per worker count). Absolute numbers
   are reported at every code review with the JVM, CPU and core count.
6. **Setup may be slow.** Engine build, wiring, table creation, first transitions and query creation may allocate and
   compute; the first ticks warm caches.
7. **No preview or incubator features** (section 2).

## 9. What ecs needs from gaia and inject

Published versions used: parent `2026-11-01`, gaia `0.1.2`, inject `0.1.1` (latest on Maven Central).

**Used as they are.**

- gaia-processing: `StepProcessor` and `Step` (rounds, deferral, meta-annotations for `@GroupingAnnotation` and
  `@AspectAnnotation`), `AnnotationReader`, `Diagnostics`, the `source` code model with `JavaFile` and
  `ClassName.generatedName`, `GeneratedSources`, `MoreElements`/`MoreTypes` (accessibility checks);
  gaia-processing-testing for processor tests.
- gaia-core: `Preconditions` for input checks.
- inject: `@Inject`, `@IntoSet` (contributions and descriptors), `@Provides` with `@Default` (empty sets,
  `EngineConfig`), `@Singleton`, `@ExposeAs`, `@PreDestroy`, conditions, `Injector.builder()` overrides, and
  inject-processor processing the sources ecs-processor generates in a later round.

**Prerequisites.** None blocking. Milestone documents record what they discover (Milestone 13: inject has no
per-injector condition properties, worked around with `EngineConfig` filters), with the missing feature, the reason,
the proposed API and the workaround. Optional later improvement, not needed: once gaia releases its byte readers and
writers (in its sources after 0.1.2), serialization could use them instead of `java.io.DataInput`/`DataOutput`.

No structural blocker is known. Milestone 1's end-to-end test verifies the inject behaviours the design relies on:
factories for classes ecs-processor generates, a default factory for a host that only a generated class depends on,
and `@Default` empty set providers next to `@IntoSet` contributions.

## 10. Points for the vision gate

Choices that shape everything and are cheap to change only now:

1. **Component model: interfaces of accessors** ([accessor-components](decisions/accessor-components.md),
   superseding [flyweight-components](decisions/flyweight-components.md)). The owner's criterion was the more
   performant of two models: plain classes copied into reusable flyweights around each call, or interfaces of accessors
   implemented by generated views over the columns. The Milestone 1 spike measured both in the exact shape each would
   generate ([milestone-1-spike](benchmarks/milestone-1-spike.md)). On the aarch64 development machine accessors win:
   the weighted geometric mean of accessor / flyweight is 3.44 (interval [3.27, 3.61]), every common-case cell favours
   accessors (1.90 to 3.27), and it is still about 1.59 without the wide-component workload; flyweights win only
   tracked writes at 10k and 100k entities (0.85, 0.76). Accessor loops reach 0.56 to 1.11 of the idiomatic loop in
   the common case, flyweight loops 0.29 to 0.41, because only the accessor loop vectorizes. No x86-64 machine with
   AVX2 was reachable; **the owner decided on the aarch64 result alone** at the spike gate. The spike stays in
   `ecs-benchmarks`, so x86-64 can still be measured. Choices that come with the model, made in this revision and
   submitted with it: properties as `T name()` / `void name(T)` pairs (the shape measured), with reserved names and
   no raw types; defaults from an optional `@Defaults` method run once per world, with non-null reference properties
   checked after it; `@Read` views whose setters throw `UnsupportedOperationException`; values always set through
   views (`Store.get` replaces `read`/`write`, every add returns a view on the added values, templates take
   `with(Class, Consumer)`); recording adds and removes allowed on `@Read` stores, immediate adds and removes only on
   stores the world owns; the events of an immediate add dispatched at the next call, after the caller set the values;
   tags as empty interfaces only; a relationship's target as a getter-only property set by
   `RelationStore.add(commands, source, target)`; `@NotSerialized` in place of `transient`.
2. **Decided by the owner:** the delta and the entity handle are annotated parameters, `@Delta float` and
   `@EntityId long` ([parameter-annotations](decisions/parameter-annotations.md)), and the delta stays a `tick`
   argument. Also decided: one handle type per system from the engine, typed by its host, with `bean()`, an optional
   group and its own `tick`, system method names being unique per class
   ([unified-system-handles](decisions/unified-system-handles.md)); systems can be defined outside any group
   (`@Standalone`, [standalone-systems](decisions/standalone-systems.md)); ordering constraints can name one precise
   system and keep no numeric priorities ([system-ordering](decisions/system-ordering.md)); every group is a graph of
   its systems, from which parallelism follows (section 7.11); ecs ships `@Update` and `@Render` with pre and post
   phases ([group-phases](decisions/group-phases.md)); systems provide values to later systems without boxing
   ([provided-values](decisions/provided-values.md)); `Engine` and `World` stay separate types with these names
   ([engine-world-split](decisions/engine-world-split.md)).
3. **Decided by the owner:** structural changes (creating or destroying entities, adding or removing components and
   tags, spawning templates, re-targeting relationships: anything that moves an entity between tables) recorded
   during a tick apply at the end of the tick, and the user decides where they apply earlier by placing `@Flush`
   systems; never automatically after every system ([deferred-commands](decisions/deferred-commands.md)).
4. **Decided by the owner:** parallelism is switched on by a user-provided `ThreadFactory`
   (`EngineConfig.workers(threadFactory)`), which is where the user accepts the contract that systems share mutable
   state only through components and declared resources; without it everything runs on the loop thread. Groups are
   then parallel unless declared `parallel = false` (the shipped `@Render`), and `EngineConfig.parallel(group,
   boolean)` overrides a declaration ([worker-threads](decisions/worker-threads.md),
   [scheduling](decisions/scheduling.md)).
5. **Build settings in the ecs POMs**, both overrides approved by the owner
   ([build-overrides](decisions/build-overrides.md)):
   - *Lint.* In the modules compiled with annotation processors (`ecs`, `ecs-tests`,
     `ecs-benchmarks`), append `-Xlint:-processing` with `<compilerArgs combine.children="append">` (and the
     processors with `<annotationProcessorPaths combine.children="append">`), as inject's examples do, keeping the
     parent's flags, Error Prone and NullAway. gaia's `StepProcessor` claims no annotation, so inject-processor and
     ecs-processor leave `@Inject`, `@Component` and the rest unclaimed, and javac's `processing` lint is fatal under
     `-Werror`.
   - *Visibility, an override.* Components are interfaces and have no fields, so they need no suppression. The
     approved suppression of `VisibilityModifier` for component files stays only in `ecs-benchmarks`, for the spike's
     flyweight classes (kept so the spike can be rerun), and Milestone 1's plan gate added two more, for
     `GeneratedSystem`'s `protected` fields and the spike's long `load`/`store` parameter lists
     ([build-overrides](decisions/build-overrides.md)).
   - *Generated code.* Everything ecs-processor generates compiles without warnings under the parent's
     `-Xlint:all -Werror` (explicit constructors in every generated public class, `@Deprecated` copied onto the
     overrides of deprecated accessors, no cast where a column is already `Object[]`) with no raw types and one kind
     of unchecked cast: the typed view of a reference column whose
     property type is parameterized (`(List<Item>[]) column`, Java having no generic array creation), confined to a
     private one-line helper annotated `@SuppressWarnings("unchecked")` in the generated class. It is sound because
     only generated code stores into that column, from the typed setter. Nothing in the public API or in user code
     needs a suppression. `ecs-tests` compiles user code with those flags.
   - *Benchmarks.* The parent already excludes generated sources from Error Prone; Milestone 1 verified that JMH's
     generated sources need no further exclusion.
6. **Decided by the owner at the Milestone 1 spike gate:** zero allocation is gated by exact per-thread counts
   (`ZeroAllocationTest`, `BenchmarkAllocationTest`), and JMH's `gc.alloc.rate.norm` is reported only, since its
   profiler counts JMH's own threads too ([benchmark-gates](decisions/benchmark-gates.md), section 8.1).
