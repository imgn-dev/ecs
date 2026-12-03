# ecs — Vision

`ecs` is an entity-component-system library for Java 25. Users write components as their own types (classes
with fields, interfaces of accessors, or both) and systems as annotated methods. An annotation processor built on
`gaia-processing` generates the storage access, the iteration loops and the wiring, and the
[inject](https://github.com/imgn-dev/inject) framework assembles everything before the first `tick`. The developer
experience is simple because the generator absorbs the complexity.

This document fixes the goals, the system model, the architecture and the principles every milestone builds on.
Design decisions are indexed in [DECISIONS.md](DECISIONS.md), each with its own record under `decisions/`.

## 1. Goals

1. **Runtime speed above everything once `tick` has run.** The hot path (anything reachable from a `tick` call)
   allocates nothing in steady state, uses no reflection and no boxing, has no per-entity virtual dispatch and no
   megamorphic call site that generated code can avoid, and iterates dense primitive arrays.
2. **A simple developer experience.** A component is a user type: a class with fields, an interface of accessors, or a
   mix of both. A system is a method whose parameters say what it needs. A group of systems is ticked with one call.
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
- **Final component types, records and enums included.** The processor generates a subclass of every component
  ([component-shapes](decisions/component-shapes.md)), and a record constructed per entity per tick would allocate.
- **Releases and versioning.** Out of scope for this document.

## 3. The system model

### 3.1 Restated

This restates the system model the project owner set out, and is the model the whole design serves.

- **A system is an annotated method.** Its parameters declare what it needs: usually components, sometimes other
  things such as the time delta. One user class may define several systems. Components are user classes.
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

**Components** are whatever types the user writes, marked `@Component` so that the processor generates their storage
code in their own module ([component-marker](decisions/component-marker.md),
[component-shapes](decisions/component-shapes.md)). A component is a class or an interface; the only restriction is
that it is not `final`, so records and enums are not components. Its stored members are its accessor pairs and its
instance fields:

```java
@Component
public interface Position {        // accessors: the fastest shape
    float x();
    void x(float x);
    float y();
    void y(float y);
}

@Component
public interface Velocity {
    float dx();
    void dx(float dx);
    float dy();
    void dy(float dy);
}

@Component
public class Health {              // fields: a plain class
    public int points = 100;
    private int armor;             // any visibility

    public void hit(int damage) { points -= Math.max(0, damage - armor); }
}

@Component
public interface Enemy {}          // nothing stored: a tag

@Component
public abstract class Frozen {}     // a tag too
```

The processor generates one subclass per component, `$C$$Impl`, and gives each member the fastest mechanism its
shape allows:

- **Accessor pairs** (`T x()` with `void x(T)`, abstract, in an interface or an abstract class) are implemented
  directly on the storage columns: a getter returns `column[row]`, a setter stores into it. Nothing is copied. A getter
  without its setter, or a setter without its getter, is a compile error.
- **Instance fields**, declared in the component or inherited from a supertype, are copied from the row into the
  instance before a system call and written back after it (a flyweight). A `final` instance field is a compile error
  (the owner's decision): an instance the engine builds cannot hold a per-entity value in it. Static fields are not
  stored.
- **Concrete methods**, `default` methods included, are left as written; they read the fields and call the accessors
  like any other code. Any other abstract method is a compile error.

A class may mix fields and accessors. Stored members are of a primitive, enum or reference type (parameterized ones
such as `List<Item>` included); a field typed by a type variable of a generic supertype takes the type the component
gives that variable, and an unresolved type variable is a compile error. Serialized components accept only primitives,
`String`, enums and entity references (section 7.14). Generated members are named with a leading `$`, so a component's
own members whose names start with `$` are a compile error. A component that extends or implements another component,
and a generic, inner, local, anonymous, sealed or private component type, is a compile error, as is a field declared in
a supertype of another module, which generated code cannot reach without `opens`.

**Layout order.** Columns are ordered by type, then by kind, then by name, so the order is the same whether a type
comes from sources or from class files (whose member order Java does not specify): the superclass chain from the
topmost class down, then the interfaces depth-first in `extends`/`implements` order, each type once, the component
last; within a type, its fields, then the accessor pairs it declares (a pair belongs to the type that declares its
getter; an accessor inherited along several paths is one pair), each by name. Two stored members with the same name
are a compile error.

**Constructors.** `$C$$Impl` calls the component's no-argument constructor, or, without one, its only non-private
constructor, passing each parameter's zero value (`0`, `false`, `null`); several non-private constructors without a
no-argument one, only private constructors, or a constructor declaring checked exceptions are compile errors, and a
constructor that throws on those values fails engine build with its exception. The generated constructor gives the
instance its own one-row columns before calling `super(...)` (Java 25's flexible constructor bodies), so setters that
a constructor calls already work: they set the defaults.

A component value is any instance of the type: `new Health()`, the user's own implementation of an interface, or
`world.newValue(Position.class)`, which returns a new detached `$C$$Impl` on its own one-row columns (an allocation:
a setup-time call, like `new`). A new detached value holds the defaults: what the constructor produces, zeros for an
interface's accessors. Values are copied member by member everywhere (`world.add`, templates, commands), so
references are copied shallowly. The `@Component` Javadoc and the user documentation say, with the spike's numbers,
that accessors avoid the per-call copy, so they are the faster choice in hot systems; fields stay fully supported.
An instance a system receives as a parameter is valid only during the call, whatever its shape: kept, its fields are
overwritten by the next row, and its accessors read whichever row it is placed on next.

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
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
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
| a `@Component` type `C` (not a tag) | the entity's `C`, as a reusable `$C$$Impl` placed on its row: accessors read and write the columns; fields are loaded before the call and written back after it unless `@Read` |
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

    var position = world.newValue(Position.class);   // a detached value of an interface component
    var velocity = world.newValue(Velocity.class);
    for (int i = 0; i < 10_000; i++) {
        position.x(i);
        velocity.dx(1);
        long entity = world.create();
        world.add(entity, position);    // copies the members; the instance is not kept
        world.add(entity, velocity);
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
  `@IntoSet`): the layout, published as a constant that later compilations read (one column per stored field and per
  accessor pair, in layout order (section 3.2), each with its member name, shape, type, kind and whether it is an
  `@EntityRef`); the copy of a value into a row and out of it, through the component's own members, so any instance
  of the type works; the binary codec; the default values (from a new detached `$Position$$Impl`); and the factories
  of the typed store and of `$Position$$Impl`.
- **Component implementation** (`$Position$$Impl`, public final, in the component's package): extends the class or
  implements the interface. It holds the column arrays as fields, set by `$attach(table, firstColumn)` once per table
  (it fetches its own columns, so no signature grows with the column count), and the row, set by `$row(int)` once per
  row. Accessor methods read and write `column[row]`; fields are copied by `$load()` and `$store()`, directly where the
  generated code can reach them, otherwise through `static final` `VarHandle`s (private fields, and package-private or
  `protected` fields of a supertype in another package), obtained once, when the class initializes, with
  `MethodHandles.privateLookupIn` on the class that declares the field (legal without `opens` because that class and the
  generated class are in the same module) and invoked with exact types (`(float) X.get(this)`), which C2 reduces to a
  plain field access. Every generated member's name starts with `$`. Being in the component's package, the class also
  lets generated code elsewhere reach package-private members. Every instance starts on its own one-row columns, which
  its constructor creates before `super(...)`; a detached instance (`world.newValue`) stays on them, so values and the
  hot path share one class.
- **Typed store** (`$Position$$Store extends Store<Position>`, final): every operation (`read`, `write`, `has`, `add`
  and `remove` through `Commands`, cursor reads) implemented with direct static calls into the descriptor. A user call
  site such as `positions.read(entity, scratch)` always sees this one receiver class, so it is monomorphic
  ([typed-stores](decisions/typed-stores.md)). The engine creates one store instance per system (and per worker), each
  carrying the system's change stamp (section 7.7); they are all the same final class.
- **System class**, one per system method (`$Movement$$move$$System extends GeneratedSystem`, final, in the host's
  package): the iteration loop (section 4.3), one `$C$$Impl` per component parameter as a final field, and the declared
  access, aspect, group, ordering constraints and flags as constants reported to the engine. Loop variants are bounded
  to two bodies: one for tables without stamp columns, one that stamps. Inside a body, the presence of each `@Nullable`
  component and whether each writable component is tracked are per-table locals, so the per-row branches on them are
  perfectly predictable (and unswitched by C2 when it can); the variant count does not grow with the parameter count.
  - *`Commands`, `Store`, `Query`, `World` parameters*: instances handed to the constructor by the engine, passed
    straight through.
  - *Interval systems*: the accumulator check before the loop.
  - *Value parameters*: the slot (a `FloatValue`, say, a final class) handed to the constructor; its field is read
    once per run into a local. *Providers*: the returned value stored into the slot's field.
  - *`@Parallel` systems*: a `run(table, fromRow, toRow)` entry point; the engine creates one instance of the system
    class per worker, each with its own `$C$$Impl` instances and stores, and one command buffer per chunk.
- **Observer class**, one per observer method: batch methods over the entities an event affects (section 7.8).
- **Contribution** (`$Movement$$Systems`, public final, in the host's package): an `@Inject` constructor taking a
  `Provider` of the host, `@IntoSet(SystemContribution.class)`, and a factory method that creates the host's system
  and observer classes with `new` given the engine's component ids, so the engine never uses reflection. The factory
  method obtains the host once, when the first of its members passes the engine's filters (section 7.18), and shares
  it among them, so a host whose members are all filtered out is never created; its dependencies must still be bound,
  because inject checks every binding when the injector is created. The host's conditioning annotations (such as
  `@ConditionalOnProperty`) are copied onto it, so a host absent from the graph takes its systems with it.

inject's processor, which runs in the same compilation, sees the generated contributions in the next round and
generates their factories, plus a default factory for each host without an `@Inject` constructor (inject's
`PlanStage` does this for in-compilation dependencies with an accessible no-argument constructor).

- **Phase and value descriptors** (`$PreUpdate$$Phase`, `$RenderAlpha$$Value`, public final, contributed with
  `@IntoSet`), one per `@PhaseAnnotation` and `@ValueAnnotation` type: a phase's group and its `before`/`after`
  relations, a value's kind and type, by binary name. The engine thus knows every phase and value whose module is on
  the path, used by a system or not, without reflection; generated system classes also record the value types they
  were compiled against, so a value recompiled with another type fails engine build with a clear message, as
  component layouts do (section 7.18).

The processor checks everything it can: components (their shape, members, constructors and serializability), parameter
types, conflicting annotations, aspects that can never match (`@With(A)` and `@Without(A)`), two system methods with the
same name in one class, a method carrying two group or phase annotations or one of them with `@Standalone`, ordering
targets (section 7.9), ordering and phase cycles within the compilation, value annotations (section 7.19), writes that
`@Parallel` makes unsafe (section 7.11), and inject interception: an intercepting annotation on a system method, or on
its class (whose class-level sweep would intercept the system methods), is an error, because interception allocates per
call. The meta-annotations `@GroupingAnnotation`, `@PhaseAnnotation`, `@ValueAnnotation` and `@AspectAnnotation`, and
`@Standalone`, are retained in class files, so the processor recognizes groups, phases, values, aspects and standalone
systems declared in other modules, including the systems an ordering constraint names. A standalone system uses the same
generated system class as a grouped one.

### 4.2 Engine build

`World` and `Engine` are `@Singleton` beans of the `ecs` runtime with `@Inject` constructors (the implementation
classes `@ExposeAs` their interfaces). `World` depends only on the set of component descriptors and `EngineConfig`:
building it assigns each component an `int` id, in a deterministic order (by binary name), and builds the layouts,
the stores and the empty-table root. Hosts may inject `World` directly. `Engine` depends on `World`, the sets of
`SystemContribution`s, phase descriptors and value descriptors, and `EngineConfig`; hosts that need it inject
`Provider<Engine>`, since it depends on them. Its `@PreDestroy` method stops the workers when the injector closes;
`Engine.close()` does the same. `EngineConfig` is a `@Default` binding that users override with
`Injector.builder().bind(...)`, and the component, contribution and value-descriptor sets have `@Default` empty
providers, so an application with no systems, components or provided values still builds (the phase set needs none:
`ecs` always contributes its shipped phases). Building the engine:

1. merges the phase and value descriptors, rejecting phase cycles and checking value types; each value's slot is a
   field of its descriptor, a `@Singleton` bean created by inject during engine build (section 7.19);
2. calls each contribution's factory method, given the component ids and the value slots, to create the system and
   observer instances;
3. indexes every system by host class and method name, for handles (section 7.1); checks one provider per value and
   a provider for every consumed value;
4. per group, orders the systems (explicit, phase and provider constraints), computes the access conflicts and builds
   the group's graph (section 7.11);
5. if `EngineConfig` has a user-provided `ThreadFactory`, creates the worker threads with it (section 7.11); each worker
   allocates its own per-worker system instances, `$C$$Impl` instances and command buffers on its own thread, so they
   land in its thread-local allocation buffer, away from other workers' (section 7.11).

Nothing found during this step is looked up again on the hot path.

### 4.3 Hot path

`SystemGroup.tick(float delta)` runs the group's graph, all phases included (`SystemHandle.tick(float delta)` runs its
one system the same way). For each active system, the scheduler calls the generated
system's public `run` method once; the system iterates its own array of matching tables (one virtual call per system per
tick, never per entity). The generated loop walks
the system's matching tables, and for each table, its rows:

```java
// Generated for Movement.move(Position, @Read Velocity, @Delta float), stamp-free variant — simplified.
public final class $Movement$$move$$System extends GeneratedSystem {
    private final Movement host;
    private final $Position$$Impl position = new $Position$$Impl();   // reused for every entity
    private final $Velocity$$Impl velocity = new $Velocity$$Impl();

    @Override
    public void run(float delta) {
        for (int t = 0, count = tableCount; t < count; t++) {   // this system's matching tables
            var table = tables[t];
            int n = table.size();
            if (n == 0) { continue; }                      // churn leaves empty tables: skip them first
            position.$attach(table, positionColumn);      // column lookups once per table
            velocity.$attach(table, velocityColumn);
            for (int row = 0; row < n; row++) {
                position.$row(row);
                velocity.$row(row);
                host.move(position, velocity, delta);      // monomorphic; inlined unless the method is large
            }
        }
    }
}
```

Position and Velocity are accessor interfaces, so nothing is copied: once `move` is inlined, `position.x()` is a load of
`x[row]` from an array C2 can keep in a register, as in a hand-written SoA loop, which C2 may then vectorize (the spike
measured throughput, not vectorization). For a component with fields, the loop calls its `$load()` before the call and
its `$store()` after it (the write-back, skipped for `@Read`); the instance is a field of the system, so escape analysis
cannot replace its fields with registers: each field costs a store and a load to a line that stays in L1, and the object
stores keep C2 from vectorizing the loop. That is the price of fields, which the documentation states with the spike's
numbers ([component-shapes](decisions/component-shapes.md), [milestone-1-spike](benchmarks/milestone-1-spike.md)).

Reference fields are compared before they are written back, tracked or not, so an unchanged reference costs no GC write
barrier; reference accessor setters store without comparing. In the stamping variant, a tracked component is compared
bit by bit (`Float.floatToRawIntBits`, so `NaN` and `-0.0f` count) and the row stamped when any member changed (section
7.7): for fields at write-back, for accessors by reading the row's tracked columns before the call and comparing them
after it, since setters never stamp (one implementation class per component keeps every call site monomorphic). Each
table also keeps its latest stamp per tracked component, never lower than any row stamp in it, so a `@Changed` system
skips tables nothing touched since its last start. Row moves, spawns, snapshot loads, adds and `Store` writes raise it
(`max`), the clamp covers it, and generated loops raise it once per table (once per chunk for `@Parallel`) from a local
flag, never once per row. If the user method throws, the stamping variant's generated `catch` compares and stamps the
current row and raises the table's latest stamp before rethrowing, so writes that persist (*Failures* below) are never
missed by `@Changed` systems; the `try` costs nothing until it throws. A system must not write through a `@Read`
parameter: fields of one are not written back, but accessor writes reach storage unstamped and race with systems that
the scheduler runs concurrently because the access was declared a read. Observers stamp like systems (section 7.8).

**Failures.** If a system or observer throws, the tick stops starting systems; workers catch the `Throwable` into a
preallocated slot and still leave the tick they joined, so nothing hangs. The command buffers recorded since the last
flush are discarded (component values already written stay written, the throwing system's accessor writes included, and
anything an earlier `@Flush` applied stays applied; the structure is always consistent). If an observer throws during
a flush (or between ticks), the rounds already applied stay applied and the rest of the flush is discarded, the in-tick
state is reset, and the first throwable is rethrown on the loop thread with the others suppressed. Calling `tick` from
inside a tick (a system or observer ticking a group or a single system) throws `IllegalStateException`, as does calling
`tick` while a query cursor opened between ticks is still open.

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
| `ecs-docs` | `ecs/ecs-docs/` | — | The user guide published at `https://imgn.dev/ecs/`: its Markdown pages, the generator that renders them, and the compiled examples they quote | no |

**Dependencies and build order.** `ecs-processor` depends on `gaia-processing` only and names the ecs annotations by
their qualified names, so the runtime never lands on the processor path and the processor never depends on `ecs`. Its
own tests compile sources with gaia-processing-testing, declaring the annotations they need in the test sources;
tests that need the real runtime live in `ecs-tests`. `ecs` depends on `inject` and `gaia-core`, and is compiled with
both `inject-processor` (for its own beans) and `ecs-processor` (for `ChildOf`), so `ecs-processor` comes first in the
reactor. Milestone 1 verifies that a reactor module resolves on `annotationProcessorPaths`; the fallback is a
hand-written `ChildOf` descriptor checked against a generated one in `ecs-tests`. `ecs-testing` depends on `ecs` and
AssertJ. Users add `ecs` as a dependency and both `ecs-processor` and `inject-processor` to their processor path.

## 6. Storage model

Chosen in [archetype-soa-storage](decisions/archetype-soa-storage.md).

- **Archetype tables.** Entities with the same set of components share a table. A table has a `long[]` column of entity
  handles and one **column** per stored member (field or accessor pair) of each of its data components: a primitive
  array (`float[]`, `int[]`, `long[]`, `double[]`, `boolean[]`, `byte[]`, `short[]`, `char[]`) for primitive members,
  and a typed reference array (`String[]`, `Sprite[]`) for reference members. Tags have no column: they only distinguish
  tables. Tracked components add two `int[]` stamp columns, changed and added (section 7.7). Rows are dense: removal
  swaps the last row in, and the entity column says whose record to update.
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

Why this layout: per-entity systems are the dominant cost of a game loop, and they read a few members of a few
components for every entity of a set. Archetype SoA tables turn that into linear scans of primitive arrays: the bytes
fetched are the members of the components the systems take, the hardware prefetcher sees sequential streams, and the JIT
can hoist bounds checks. Sparse sets make structural changes cheaper but put an indirection in every multi-component
iteration; arrays of component objects add a header and a pointer chase per component, and their locality depends on the
garbage collector. Structural changes, which are rarer than iterations, pay instead.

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

Section 6. An accessor component costs only the members a system touches. A component with fields is copied whole
into its instance even when a system reads one field, so the guidance for fields is many small components rather than
few large ones; the benchmarks track the cost per field.

### 7.3 Safe structural changes

The rule: while anything iterates, the world's structure is frozen, and structural changes are buffered
([deferred-commands](decisions/deferred-commands.md)).

- **Recording.** `Commands` buffers (create, destroy, add, remove, spawn from a template, activate or deactivate a
  system) are preallocated and laid out like tables: per component, one typed array per stored member, plus
  `int`/`long` arrays for the operations. Adds copy values in through the typed store, with no dispatch:
  `positions.add(commands, entity, position)`, or `enemies.add(commands, entity)` for a tag. Adding a component the
  entity already has (at that point of the flush, or between ticks) overwrites its value in place, without a table
  move; adding a tag it already has does nothing.
- **Applying.** The flush walks the operations in order; an add or spawn is a row move plus one `System.arraycopy`
  per column from the buffer's column, which needs no per-type code, so applying a buffer has no per-entity
  dispatch.
- **Provisional handles.** `commands.create()` returns a provisional handle: bit 63 set, then the buffer's id and a
  sequence number, so it is unique across the buffers of a flush and never equal to a real handle (real generations
  stay below 2^31). It can be used, including as a value, in
  any buffer of the same flush that is applied after the one that created it, or later in that same buffer; any
  other use throws at the flush (one compare per handle): at the flush, provisional handles in `@EntityRef` columns of
  recorded values (such as `childOf.parent = commands.create()`, a field: section 7.10) are remapped to the real
  handles, created in buffer order, so handles are deterministic even with workers. `Store` and `World` reject
  provisional handles (a one-bit test); keeping one past the flush is invalid.
- **During a tick.** Tables neither gain nor lose rows, so no iteration can be corrupted. Systems record into their
  own buffers (one per chunk for `@Parallel` systems). Buffers are applied at the end of the tick (of the group, or a
  system's own tick), in system
  order, then in record order, chunk buffers in chunk order. A system annotated `@Flush` has everything recorded so
  far applied right after it, as a barrier in the schedule. A structural call on `World` during a tick throws
  `IllegalStateException`.
- **Between ticks.** `World` changes are immediate, except while a query cursor is open (section 7.5): then structural
  calls throw, and code that must change the structure while iterating records into `world.commands()`, which is
  applied when the last open cursor closes.
- **Values.** Writing component values (`positions.write(entity, position)`) is not structural and is immediate; it
  counts as write access for scheduling. In a system, writing the current entity's component through a store while
  the same component is a writable parameter is overwritten by the parameter's write-back if the component has
  fields, and mixes with the parameter's accessor writes otherwise; that is documented, and the processor emits a note
  (never a warning, which would fail builds under `-Werror`) when a system has both a writable `C` parameter and a
  writable `Store<C>`.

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
`contains(entity)` and cursors; component values are read through typed stores, so every call site is monomorphic:

```java
public final class Combat {
    private final Position other;                         // scratch values of the host
    private final Health health = new Health();

    @Inject
    public Combat(World world) {
        other = world.newValue(Position.class);           // Position is an interface
    }

    @Update
    @After(Movement.class)
    void collide(@Read Position position, @Read Hitbox hitbox, @EntityId long entity,
                 @ActiveEnemy @With({Position.class, Health.class}) Query enemies,
                 @Read Store<Position> positions, Store<Health> healths) {
        for (var cursor = enemies.cursor(); cursor.next(); ) {    // the query's own cursor, reused
            positions.read(cursor, other);
            if (hits(position, hitbox, other)) {
                healths.read(cursor.entity(), health);
                health.points--;
                healths.write(cursor.entity(), health);
            }
        }
    }
}
```

`Store.read` on an entity that lacks the component throws `IllegalArgumentException`; `has` checks first.
`query.cursor()`
hands out a cursor from a small preallocated pool owned by the query (one pool per worker for `@Parallel` systems,
which get their own `Query` instances); a cursor returns to the pool when `next()` returns `false`, when it is
closed, or, in a system, when the user method returns (the generated loop resets each `Query` parameter's pool after
every call, one `int` store, so a `break` leaks nothing), so nested loops over the same query (pairwise checks) work
without allocation, up to the pool depth
(configurable, failing fast beyond it). Code between ticks can also keep dedicated cursors from `query.newCursor()`. A
`Query` parameter is read-only: its
components count as reads, and writes go through a `Store` parameter, which declares its access like a component
parameter (`@Read Store<C>` reads, `Store<C>` writes). Between ticks, a cursor freezes the world's structure while it
is open, until `next()` returns `false` or `close()` is called; cursors are `AutoCloseable`, and code that leaves a
loop early closes the cursor (try-with-resources). Queries and stores do random access by entity, so they are slower
than systems: they are for cross-set and occasional access, systems for bulk work.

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
  component, not per field), moved with the row.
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
- **Who stamps.** A system's call stamps `changed` when a tracked member's bits differ: compared at write-back for
  fields, before and after the call for accessors (section 4.3). Stores stamp the value they carry: the engine gives
  each system and observer its own store instances, which carry its start value and write only during its run
  (`IllegalStateException` otherwise; reads stay allowed), and `world.store(...)` returns stores that stamp the
  current value, for code outside systems. Adds stamp `added` and `changed`.
- **Wrap-around.** Stamps are compared with wrap-around arithmetic. When the counter has advanced 2^30 steps since the
  last clamp, the next single-threaded check point (the start of a `tick`, of a `world.query` pass, or of a
  between-ticks round) first clamps stamps and the last-start values of systems, queries and observers older than 2^29
  steps (a pass over the stamp columns, once every 2^30 steps, allocation-free), so an old stamp never reads as new.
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
- *Dispatch* is batched: one call to the observer's generated batch method per observer per round and event, which loops
  over the recorded entities with `$C$$Impl` instances and calls the user method directly; never one virtual call per
  entity. A batch stamps the members its observer changes as a system does (section 4.3); its entities span tables, so
  it raises a table's latest stamp from a local flag whenever it leaves that table, and in its generated `catch`.
  Observers of one event run in host binary name order, then declaration order.
- *Timing.* Between ticks, observers run before the `World` call returns. During a tick, they run at the flush.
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

A relationship is a component marked `@Relation` whose one `@EntityRef` field holds the target entity
([relationships](decisions/relationships.md)):

```java
@Component
@Relation(onTargetDestroyed = OnTargetDestroyed.DESTROY_SOURCE)
public class ChildOf {
    @EntityRef
    public long parent;                 // a relation's target is a field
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

The target is a field, never written back after a system call nor by `Store.write`: changing it would bypass the index,
so re-targeting is structural (adding the relationship again, through `Commands` or `World`). An accessor setter would
write the column directly, so a relation's target cannot be an accessor: a `@Relation` component is a class whose target
is a non-final `long` field marked `@EntityRef`. `ChildOf` ships with `ecs` as the hierarchy relationship. An entity has
at most one instance of a relationship component (no multi-target pairs), which keeps relationships ordinary components
in ordinary tables.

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
system class, with its own `$C$$Impl` instances and stores, and records into one command buffer per chunk. Chunks could
touch the same other entities, so the processor rejects, on a `@Parallel` system, writable `Store` parameters and
`@Read Store` parameters of components the system writes; writes to other entities go through `Commands`. Chunk
boundaries are fixed per tick and command buffers are merged in chunk order, so the result is deterministic. Without
worker threads, a `@Parallel` system runs on the loop thread in one chunk.

**False sharing.** Per-worker state is written for every entity, so it must not share cache lines between workers. Each
worker allocates its system instances, `$C$$Impl` instances and buffers itself, on its own thread, at engine build, so
they come from separate thread-local allocation buffers; per-worker bookkeeping that the runtime owns (buffer cursors,
barrier slots) is padded to 128 bytes. A copying collector may later move objects next to each other; the parallel
scaling benchmark of the milestone that delivers parallelism detects that, and a remedy (re-allocating per-worker state
after a full GC, or padding fields added to the generated `$C$$Impl` classes) is chosen there if needed. `@Contended` is
not used: it requires `-XX:-RestrictContended` outside the JDK.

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
        .with(position)                 // values copied in (references shallowly)
        .with(new Health())             // points = 100, the class's default
        .tag(Enemy.class)
        .build();
var archer = goblin.derive().with(new Bow(5)).build();

long entity = world.spawn(archer);       // or commands.spawn(archer) during a tick
```

A template stores its values in a private one-row table of its target archetype, which systems and queries never
match. Spawning resolves the target table once (cached in the template) and inserts a row with one array copy per
column: no transition lookups and no allocation. Templates can be serialized (section 7.14).

**Per-spawn values.** A template holds defaults; values that differ per entity are written right after the spawn by
adding the component again, which overwrites it in place (section 7.3). A named, parameterized recipe is a plain
method of an injected class; the calling system passes its stores, so the scheduler sees every access:

```java
public final class Enemies {
    private final Template goblin;
    private final Position position;                    // reused for every spawn

    @Inject
    public Enemies(World world) {
        position = world.newValue(Position.class);
        var health = new Health();
        health.points = 30;
        goblin = world.template()
                .with(world.newValue(Position.class))   // a default, overwritten at each spawn
                .with(health)
                .tag(Enemy.class)
                .build();
    }

    /** Spawns a goblin at (x, y). */
    public long goblin(Commands commands, Store<Position> positions, float x, float y) {
        long entity = commands.spawn(goblin);
        position.x(x);
        position.y(y);
        positions.add(commands, entity, position);   // the goblin already has a Position: overwritten in place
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

Each goblin costs one row insertion and one value write at the flush: no allocation, no lookup by class, no
virtual call. Between ticks, the same recipe uses `world.spawn(goblin)` and a store from `world.store(...)`. Entity
factories built from lambdas (`e -> e.set(...)`) are not provided: a capturing lambda and component instances per
spawn allocate, the engine would call every factory through one megamorphic interface call site per entity, and
each `set` would move the entity to another table ([templates](decisions/templates.md)).

### 7.13 Tag components

A `@Component` type with no stored member (no stored field, no accessor pair) is a tag: an empty interface, or a class
or abstract class without stored fields. It has no columns, never appears as a component parameter (the processor
rejects that), and is used in aspects (`@With(Enemy.class)`), through its store (`Store<Enemy>` parameters are legal:
`enemies.add(commands, entity)`, `enemies.has(entity)`), with `world.add(entity, Enemy.class)` between ticks, and in
templates. Adding or removing a tag moves the entity between tables like any component.

### 7.14 Serialization

([serialization](decisions/serialization.md)) The processor generates a binary codec per component (one read or write
per column, in layout order), and the runtime writes and reads world snapshots: the component catalogue (stable
names, member names and types; an accessor column is named after its accessor), the entities with their generations, and
the tables column by column.

- **Member types.** A serialized component's stored members are primitives, `String`, enums (written by name) or `long`
  entity references marked `@EntityRef` (on the field, or on an accessor pair's getter). Any other reference member must
  be a `transient` field (accessor columns are always serialized), or the component marked
  `@Component(serialized = false)`; otherwise the processor reports an error. User codecs for other types are not
  provided.
- **Evolution.** On load, members are matched by name: a member missing from the snapshot gets the component's default,
  a member missing from the type is skipped, and a member whose type changed is an error unless it is a widening
  primitive conversion.
- **Entities.** `@EntityRef` members are remapped on load into a non-empty world.
- **I/O.** Serialization is not on the hot path; it streams through `java.io.DataOutput`/`DataInput`.

### 7.15 Parallelism inside a system and between independent systems

Section 7.11.

### 7.16 Low allocation and low garbage pressure

Covered by construction: one reusable `$C$$Impl` per component parameter instead of per-entity objects, preallocated
columnar command buffers with values copied in, growable arrays that keep their capacity, reusable cursors and handles,
batched observers with preallocated side buffers, intrusive relationship lists, preallocated worker coordination, no
lambdas or iterators on the hot path, and no boxing (generated code is specialized per stored member type). Every
milestone's benchmarks assert zero allocation per tick in steady state (section 8).

### 7.17 Dependency injection through inject

Section 4: hosts are inject beans and can receive any dependency; the engine is itself a `@Singleton` bean built from
`@IntoSet` contributions, configured through an overridable `EngineConfig` binding; `World` is injectable directly and
`Engine` through `Provider<Engine>`. A host can be a `@Singleton` shared with the rest of the application, or unscoped
and owned by the engine. Tests replace dependencies with `Injector.builder()` overrides, and `ecs-testing` wraps that.
See [inject-wiring](decisions/inject-wiring.md).

### 7.18 Modularity

- **Separate compilation.** Components, systems and groups can live in different Maven modules and JPMS modules: each
  module is processed on its own, its descriptors and contributions are found by inject at runtime, and component ids
  are assigned when the `World` is built, never at compile time. Each descriptor exposes a hash of its layout (per
  column, its member name, shape, type, kind and `@EntityRef`), and each generated system and observer class carries the
  hashes it was compiled against; building the engine fails with a clear message when a component module was recompiled
  with a different layout but its users were not.
- **Several engines.** One injector holds one engine (they are singletons). A process that needs several worlds (rooms
  of a server, a client and a server in one JVM) creates one injector per engine; `ecs-testing` does the same per
  test.
- **Module path.** No runtime reflection and no opened packages (the `VarHandle`s for fields generated code cannot reach
  directly are obtained by the generated class in its own module, at class initialization); generated providers are
  registered with inject's `register-factories` Maven goal or by hand.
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
  (section 4.2): `FloatValue`, `IntValue` and the other primitive kinds, or `ObjectValue<T>`, all final classes of
  `be.imgn.ecs.spi`. Generated systems receive their slots at construction, so a provision is one field store and a
  read one field load, monomorphic and without boxing; no `Provider<Float>` or other wrapper is involved. A reference
  value is stored as is, not copied.
- **Visibility.** In a parallel group, the graph edge from provider to consumer passes through the scheduler's atomic
  counters, which give the happens-before edge. Across ticks, the hand-off to the workers at the start of a tick and
  the barrier at its end order every write of one tick before every read of the next, whichever threads run them.
- **Scope.** Values are transient: they persist until the next provision, but are not change-tracked, not
  observed, and not part of snapshots (section 7.14).

## 8. Performance principles

1. **No allocation in steady state** on anything reachable from `tick`: verified exactly, by reading the allocated bytes
   of the loop thread and of every worker over N ticks after warm-up (with entity churn where the benchmark has it) and
   expecting zero, in `ecs-tests` and in an allocation test per benchmark workload. JMH's GC profiler counts every
   thread, its own included, so it cannot apply this rule ([milestone-1-spike](benchmarks/milestone-1-spike.md)). The
   same holds for `World`, `Store` and `world.commands()` operations between ticks: loop code that creates and destroys
   entities every frame allocates nothing in steady state, and should use typed stores rather than the generic
   `world.add(entity, value)`, which looks the component up by class (through a `ClassValue` that maps each runtime
   class, a user subclass or implementation included, to its component type once; a class that is two components at once
   is rejected).
2. **No reflection, boxing or lambdas on the hot path**; generated code is specialized per type. The `VarHandle` of a
   field generated code cannot reach directly is a `static final` constant of the generated class, which C2 reduces to a
   plain field access.
3. **No per-entity virtual dispatch.** One virtual call per system per tick (scheduler → generated system) and per
   observer per round; one monomorphic call per entity (generated loop → user method), usually inlined; typed stores
   keep user call sites monomorphic; command buffers are applied with type-agnostic array copies.
4. **Loop-invariant decisions outside the loop.** Column lookups once per table; at most two loop bodies per system,
   chosen per table; per-table flags as locals, never relying on the JIT trusting instance `final` fields.
5. **Baselines per benchmark** ([benchmark-criteria](decisions/benchmark-criteria.md)): an idiomatic hand-written SoA
   loop over the same arrays (which C2 may vectorize), and, per component shape the benchmark uses, a hand-written loop
   with the structure the generated code has for that shape (accessors over attached columns, or fields loaded and
   written back). Acceptance ratios are set against the baseline of the same shape, which isolates what the library
   adds; the ratio to the idiomatic loop is reported, and so is the accessor shape against the field shape, so the
   guidance on shapes stays backed by numbers, separately for vectorizing hardware (x86-64 with AVX2 or wider) whenever
   such a machine is measured.
   Parallel features add a scaling benchmark (speed-up per worker count). Absolute numbers are reported at every code
   review with the JVM, CPU and core count.
6. **Setup may be slow.** Engine build, wiring, table creation, first transitions and query creation may allocate and
   compute; the first ticks warm caches.
7. **No preview or incubator features** (section 2).

## 9. What ecs needs from gaia and inject

Published versions used: parent `2026-12-01`, gaia `0.2.0`, inject `0.2.0` (latest on Maven Central).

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
per-injector condition properties, worked around with `EngineConfig` filters), with the missing feature, the reason, the
proposed API and the workaround. Optional later improvement, not needed: serialization could use gaia's byte readers and
writers (`ByteReader`, `ByteWriter`, released in 0.2.0) instead of `java.io.DataInput`/`DataOutput`.

No structural blocker is known. Milestone 1's end-to-end test verifies the inject behaviours the design relies on:
factories for classes ecs-processor generates, a default factory for a host that only a generated class depends on,
and `@Default` empty set providers next to `@IntoSet` contributions.

## 10. Points for the vision gate

Choices that shape everything and are cheap to change only now:

1. **Component model: decided by measurement and by the owner.** The spike at the start of Milestone 1 measured accessor
   components 1.9 to 3.3 times faster than flyweights on aarch64 in the common case
   ([milestone-1-spike](benchmarks/milestone-1-spike.md)); x86-64 is unmeasured. **Owner's decision:** components are
   whatever the user wants (fields, accessors, or both), the documentation guides users towards accessors without
   forcing them, and the only restriction is that a component is not `final`
   ([component-shapes](decisions/component-shapes.md), amending
   [flyweight-components](decisions/flyweight-components.md)). Fields keep the flyweight mechanism and its costs: every
   field of every parameter is a store and a load in L1, read or not, the object stores keep C2 from vectorizing the
   loop, and an instance is only valid during the call (a system that keeps one sees it overwritten).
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
   - *Visibility, an override.* Component fields may have any visibility, but public mutable fields are the plain-class
     shape of the owner's brief, which Checkstyle's `VisibilityModifier` rejects (test sources included). For
     `ChildOf` in `ecs`, the parent's documented hook suffices and is not an override:
     `checkstyle.visibility.ignoredAnnotations=be.imgn.ecs.EntityRef`. For component classes with public fields in the
     test sources of `ecs` and in the main and test sources of `ecs-tests` and `ecs-benchmarks` (two unpublished
     modules), which test the field shape, a module-level suppressions file restates the parent's entries and adds
     `VisibilityModifier` for component source files only (by path pattern).
   - *Generated code.* Everything ecs-processor generates compiles without warnings under the parent's
     `-Xlint:all -Werror` with no raw casts and two kinds of unchecked cast, both for a member whose type is
     parameterized: the typed view of its reference column (`(List<Item>[]) column`, Java having no generic array
     creation), and the read of such a field through its `VarHandle` (`(List<Item>) X.get(this)`). Each is confined to
     a private one-line helper annotated `@SuppressWarnings("unchecked")` in the generated class. Both are sound
     because only generated code stores into that column and that field, from the typed member. Nothing in the public API or in user code
     needs a suppression. `ecs-tests` compiles user code with those flags.
   - *Benchmarks.* The parent already excludes generated sources from Error Prone; any further exclusion JMH needs
     is verified in Milestone 1 and declared there with its reason.
