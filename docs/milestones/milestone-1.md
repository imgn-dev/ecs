# Milestone 1: Thin end-to-end slice

A user component and a user system go through `ecs-processor` and `inject-processor`, the engine is wired by inject,
and `tick` runs the generated loop over archetype tables, with the JMH harness measuring it. The milestone opens with
the component-model spike of vision §10.1, which decides how components are written before any code is generated.

## Scope

1. **Component-model spike** (§10.1, [flyweight-components](../decisions/flyweight-components.md)): hand-written loops
   in the exact shape each model would generate, the workloads, the decision rule and the record updates below. Its
   outcome is [component-shapes](../decisions/component-shapes.md) (numbers in
   [milestone-1-spike](../benchmarks/milestone-1-spike.md)): components of any shape, which the rest of this document
   specifies.
2. **Build** (§5, §10.5, [build-overrides](../decisions/build-overrides.md)): module dependencies,
   `-Xlint:-processing` and processor paths appended, the component-only `VisibilityModifier` suppression for the
   component classes with public fields that test the field shape, reactor `ecs-processor` on
   `annotationProcessorPaths` verified.
3. **`@Component` types** (§3.2, §4.1, [component-shapes](../decisions/component-shapes.md)): any class or interface
   annotated `@Component` that is not `final`. One column per stored member, in layout order (§3.2): per abstract
   accessor pair and per instance field of any visibility, declared or inherited from a supertype that is not a
   component, `transient` ones included (Milestone 12 counts them in `SerializedField.column`), for all eight primitive
   types, enums and other references. Generated per component: `$C$$Impl`, whose accessors read and write the columns
   and whose `$load()`/`$store()` copy the fields (through `VarHandle`s where generated code cannot reach them), and
   the descriptor `$C$$Component`: layout constant, value copy through the component's own members (through
   `MethodHandle`s for accessors generated code cannot call directly), default values from a new detached `$C$$Impl`,
   `@IntoSet` contribution. `World.newValue(Class)`. A member of a parameterized type
   (`List<Item>`) gets its typed column view through a suppressed one-line helper (see *Component member types and
   supertypes* below).
4. **Storage** (§6, [entity-handles](../decisions/entity-handles.md)): archetype SoA tables, dense rows with
   swap-remove, entity records, handles with a 32-bit index and a 31-bit generation, index recycling and retiring,
   cached table transitions, matching of tables against systems with bit sets.
5. **`World` between ticks** (§3.2 engine setup, §7.17): immediate `create`, `destroy`, `add(entity, value)`,
   `remove`, `has`, `isAlive`, `entityCount`; `newValue`, a setup-time allocation like `new`. When it is built, the
   `World` creates one detached `$C$$Impl` per descriptor (`newValue()`) and keeps it as the component's default
   instance, never handed out; a component constructor that throws on its zero-valued arguments thus fails `World`
   construction, hence engine build, for every component on the path, whether or not a system
   uses it.
6. **Per-entity systems** (§3.2 parameter table, system kinds): component parameters, `@Read`, `@Delta float`,
   `@EntityId long`, `World`; generated system classes (§4.3, stamp-free variant) and `$Host$$Systems` contributions
   (§4.1).
7. **Groups** (§3.2, §7.9 tie-break): user annotations marked `@GroupingAnnotation`; systems of a group run
   sequentially, ordered by host binary name, then declaration index; `engine.systems(G)` and `SystemGroup.tick`.
8. **Engine wiring** (§4.2 steps 2–3, [inject-wiring](../decisions/inject-wiring.md)): `World` and `Engine` as inject
   `@Singleton`s with `@ExposeAs`, `EngineConfig` `@Default` binding, `@Default` empty sets, component ids by binary
   name; the inject behaviours of §9 verified.
9. **Tick rules** (§4.3): a `tick` inside a tick throws `IllegalStateException`; a throwing system stops the tick, the
   in-tick state is reset and the throwable propagates unchanged. `tick` checks the delta (IAE) before the running
   tick (ISE); Milestone 5 fixes the order; Milestones 8 and 11 insert the observer and closed-engine checks.
10. **Processor checks** (§3.2, §4.1) for components, the parameters above, hosts, group annotations on methods, and
    inject interception on system methods and their classes.
11. **Measurement** (§8, [benchmark-criteria](../decisions/benchmark-criteria.md)): the `ecs-benchmarks` JMH harness
    with its per-shape and idiomatic baselines, the benchmarks below, a smoke test, and the exact zero-allocation test
    in `ecs-tests`.

## Non-goals

- `Commands`, `Store<C>`, provisional handles, `@Flush`, `World` structural calls throwing during a tick, overwriting
  a component already present, tags, `World.trim()`: Milestone 2. Until then, structural `World` calls from a running
  system are unsupported (documented), and adding a component the entity already has throws.
- Aspects, `@Nullable` components, `Query`, cursors: Milestone 3.
- No-entity and interval systems, the unique-name check, `@Before`/`@After`, phases, the shipped `@Update`/`@Render`
  lifecycle, retention checks: Milestone 4. Until then a system needs at least one component parameter.
- `SystemHandle<H>`, `engine.system`, `@Standalone`: Milestone 5. Provided values: Milestone 6. Change detection and
  the stamping loop variant: Milestone 7 (the spike measures stamping by hand only). Observers: Milestone 8.
- `ecs-processor` on the processor path of `ecs` itself: Milestone 4. `@EntityRef` and `ChildOf`: Milestone 9.
  Templates: Milestone 10.
- Worker threads, `Engine.close()` and `@PreDestroy`, access declarations: Milestone 11; the `parallel` element of
  `@GroupingAnnotation` is declared in Milestone 4 and read in Milestone 11. Codecs and `@Component(serialized)`:
  Milestone 12. Layout hashes, conditions copied onto contributions, `EngineConfig` filters, `ecs-testing`:
  Milestone 13.

## Modules

- **`ecs-parent`** (`pom.xml`): manages `jmh-core` and `jmh-generator-annprocess`, the one version checked with
  `./mvnw versions:display-dependency-updates` (the parent does not manage JMH).
- **`ecs-processor`**: depends on `gaia-processing`; tests on `gaia-processing-testing`, JUnit, AssertJ. A
  `StepProcessor` with a component step (`be.imgn.ecs.Component`) and a host step (meta-annotation
  `be.imgn.ecs.GroupingAnnotation`), registered as a `javax.annotation.processing.Processor` service and in its
  `module-info`.
- **`ecs`**: depends on `inject`, `gaia-core`, `jspecify`; `inject-processor` appended to the processor path,
  `-Xlint:-processing` appended. Packages `be.imgn.ecs` (API, annotations), `be.imgn.ecs.spi` (exported, for generated
  code; `Table` lives there, its mutators public but engine-only, as `addTable` is), `be.imgn.ecs.internal` (world,
  entity records, transitions, engine). Factories registered for the module path with inject's `register-factories`
  goal or by hand, whichever the plan finds works with `inject-processor` 0.2.0.
- **`ecs-tests`**: depends on `ecs`; test scope `ecs-processor`, `inject-processor`, `gaia-processing-testing`, JUnit,
  AssertJ. Both processors on the processor path (`ecs-processor` from the reactor). Components and group annotations
  in `src/main/java`, hosts in `src/test/java`, so separate compilation is exercised from the start.
- **`ecs-benchmarks`**: depends on `ecs`, `jmh-core`; test scope JUnit, AssertJ (the smoke test); `ecs-processor`,
  `inject-processor` and `jmh-generator-annprocess` on the processor path; an `exec-maven-plugin` execution (managed
  by the parent) running `org.openjdk.jmh.Main` on the module's class path. Benchmark state fields are initialized at
  their declaration and replaced in `@Setup`, so NullAway needs no option. The spike lands first; whether JMH's
  generated sources pass `-Xlint:all -Werror` is known then; any exclusion it needs is submitted for approval, with
  its reason, before use.
- **Checkstyle** (`ecs`, `ecs-tests`, `ecs-benchmarks`): a module-level suppressions file restating the parent's
  entries and adding `VisibilityModifier` for component files, which live in packages named `components`; it covers
  the component classes with public fields, which test the field shape. In `ecs` the pattern matches test sources only
  (`[\\/]src[\\/]test[\\/].*[\\/]components[\\/][^\\/]+\.java$`); in `ecs-tests` (separately compiled components)
  and `ecs-benchmarks`, which keep components in `src/main/java`, it matches main and test sources
  (`[\\/]src[\\/](main|test)[\\/].*[\\/]components[\\/][^\\/]+\.java$`), as §10.5 approves.
- **`ecs-testing`**: untouched.

## API sketch

```java
// be.imgn.ecs
@Retention(CLASS) @Target(TYPE) public @interface Component {}
@Retention(CLASS) @Target(ANNOTATION_TYPE) public @interface GroupingAnnotation {}   // parallel: Milestone 4
@Target(PARAMETER) public @interface Read {}
@Target(PARAMETER) public @interface Delta {}
@Target(PARAMETER) public @interface EntityId {}

public interface Engine {
    World world();
    SystemGroup systems(Class<? extends Annotation> group);    // empty group for a key no system uses
}
public interface SystemGroup {
    void tick(float delta);       // IAE: delta negative, NaN or infinite; ISE: a tick of this engine is running;
}                                 // later also closed engine (11), observer (8), open cursor (3): Milestone 5's order
public interface World {
    long create();
    void destroy(long entity);                      // IAE if not alive
    void add(long entity, Object component);       // copies the members; IAE if not alive, not a component (or two
                                                    // at once), present
    void remove(long entity, Class<?> component);  // IAE if not alive or not a component; absent: no effect
    boolean has(long entity, Class<?> component);  // false for a dead or stale handle; IAE if not a component
    boolean isAlive(long entity);
    int entityCount();
    <C> C newValue(Class<C> component);             // a new detached $C$$Impl holding the defaults (an allocation);
                                                    // IAE if not a component
}
public final class EngineConfig {
    public static EngineConfig defaults();          // later milestones add options returning modified copies
}

// be.imgn.ecs.spi (generated code only; non-generic so @IntoSet keys are plain Set<X>)
public abstract class ComponentDescriptor {
    protected ComponentDescriptor(Class<?> type, ColumnKind... columns);
    public abstract Object newValue();                  // a new detached $C$$Impl: the defaults (World.newValue,
                                                        // and once at World build: the default instance)
    public abstract void copyIn(Object value, Table table, int column, int row);  // World.add, through C's own
                                                        // members; column: the component's first; checked cast inside
    public abstract Object[] newReferenceColumn(int column, int capacity);  // new String[capacity], new Layer[...]
    // Milestone 2 adds newStore(...); Milestone 12 serialized(), serializedFields(), enumConstants(column),
    // writeColumns, readColumns and fillDefaults; Milestone 13 layoutHash(); Milestone 9 a second constructor,
    // entityRef(column), relationTarget() and onTargetDestroyed()
}
public enum ColumnKind { BOOLEAN, BYTE, SHORT, CHAR, INT, LONG, FLOAT, DOUBLE, REFERENCE }
public final class Table {
    public int size(); public long[] entities();
    public int column(int componentId);           // first column of the component in this table
    public float[] floats(int column); /* ints, longs, doubles, booleans, bytes, shorts, chars */
    public Object[] references(int column);        // the typed array (String[], Layer[]); generated code casts it
    // engine only (as addTable): append, swapRemove, moveRow, grow; Milestone 2 adds trim, Milestone 12 the
    // truncation its load rollback needs
}   // Milestone 3 adds columns(); 7 changedStamps, addedStamps, latestStamp and raiseLatestStamp
public abstract sealed class MemberInfo permits SystemInfo {   // Milestone 8 adds ObserverInfo to the permits
    MemberInfo(String host, String method, int declarationIndex);  // binary names; immutable
    public final String host(); public final String method(); public final int declarationIndex();
}
public final class SystemInfo extends MemberInfo {  // immutable class, not a record: later milestones add members
    public SystemInfo(String host, String method, int declarationIndex, String group, String... components);
    public String group();                          // the group annotation's binary name
    public List<String> components();               // binary names of the component parameters, unmodifiable
}   // Milestone 2 adds the @Flush flag; 3 the aspect; 4 phase, interval, constraints; 5 a nullable group;
    // 7 the change filters; 11 the access; 13 the group's class literal
public abstract class GeneratedSystem {
    protected GeneratedSystem(SystemInfo info);     // Milestone 5: (SystemInfo info, Object host), plus host()
    protected Table[] tables; protected int tableCount;  // read by run()
    public final void addTable(Table table);        // engine only: appends a matched table, growing the array
    public abstract void run(float delta);
    // Milestone 7 adds begin() and since(), plus attach(StoreSupport) and clampStart(int) (engine only);
    // Milestone 11 leading padding, openNode, prepareChunks, the chunk run and newWorkerInstance
}
public abstract class SystemContribution {          // Milestone 6 adds values()
    public abstract GeneratedSystem[] create(EngineContext context);
    // Milestone 8 adds observers(context); Milestone 13 adds hostType(), members() and layouts()
}
public interface EngineContext { int componentId(String binaryName); World world(); }
    // Milestone 2 adds stores() and commands(MemberInfo); 3 query(MemberInfo, ...); 6 value(String);
    // 7 the change-filtered query(MemberInfo, ...); 13 builds(MemberInfo)
```

`MemberInfo` is the common metadata of a host's members: its systems here, its observers from Milestone 8. Every SPI
call that hands a member its own state (its command buffer, its queries) takes a `MemberInfo`, so observers obtain
them exactly as systems do. Its constructor is package-private and the class sealed: only the SPI subclasses it.

The runtime creates every reference column through `newReferenceColumn`, so its runtime type is the member's type and
the cast in generated code holds; growth with `Arrays.copyOf` keeps that type.

**Component member types and supertypes** (vision §3.2, §4.1, §10.5,
[component-shapes](../decisions/component-shapes.md), [build-overrides](../decisions/build-overrides.md)):

- *A member whose type is not reifiable* (JLS §4.7: `List<Item>`, `List<? extends Item>`, `List<Item>[]`) is
  accepted. Its column is created as an array of the erasure (`new List<?>[capacity]`, `new List<?>[][capacity]`),
  and each generated class that reads or writes it gets its typed view through one private static helper,
  `@SuppressWarnings("unchecked") private static List<Item>[] items(Object[] column) { return (List<Item>[]) column; }`,
  the only suppressed statement in generated code. The cast is sound because only generated code stores into the
  column, from the typed member. It costs one `checkcast` against the erasure per table change, like any reference
  column, and C2 inlines the helper. A raw member type (`List items`) is reifiable: its column is declared in the
  unbounded-wildcard form (`List<?>[]`), which loads into and stores from a raw member without a warning (checked
  with javac 25 under `-Xlint:all -Werror`, arrays of raw types included), so it needs no helper. A field typed by a
  type variable of a generic supertype takes the type the component gives that variable; an unresolved type variable
  is a compile error, and generic component types are rejected.
- *Supertypes that are not components* are allowed, and their instance fields are stored too, in layout order
  (§3.2). Fields `$C$$Impl` cannot reach directly (private ones, and package-private or `protected` fields of a
  supertype in another package) go through `static final` `VarHandle`s obtained once, when the class initializes, with
  `MethodHandles.privateLookupIn` on the declaring class (legal without `opens`: same module). A field of a supertype
  in another module is a compile error. A component that extends or implements another component is a compile error.
- *Accessors the value copy cannot call directly* (a `protected` accessor pair declared in a supertype in another
  package: JLS §6.6.2.1 forbids calling it on a `C`-typed value from `$C$$Impl`, which still overrides it) go through
  `static final` `MethodHandle`s, exactly as fields go through `VarHandle`s: obtained in `$C$$Impl`'s static
  initializer with `MethodHandles.privateLookupIn(Declaring.class, MethodHandles.lookup())` (`findVirtual`), invoked
  with `invokeExact` with exact types (receiver cast to the declaring class, result cast to the erasure of the member
  type). Same-module rule as fields: such an accessor declared in a supertype in another module is a compile error.

`World`, `Engine` and `SystemGroup` are plain interfaces; nothing requires sealing them. (Sealed types whose
implementations sit in an internal package are fine: `ecs` is compiled as a named module, and the JVM accepts public
permitted subclasses in another package of the same run-time module, the unnamed one included.)

**Generated:** `$C$$Impl` (public final, in the component's package; extends the class or implements the interface;
the column arrays as fields, set by `$attach(table, firstColumn)` once per table, which fetches its own columns, and
the row, set by `$row(int)` once per row; accessor getters return `column[row]`, setters store into it without
comparing; `$load()` copies the fields from the row, `$store()` writes them back, comparing a reference before writing
it; its constructor gives the instance its own one-row columns before calling `super(...)`, the component's
no-argument constructor or else its only non-private one with zero-valued arguments; every generated member's name
starts with `$`); `$C$$Component` (public final, extends `ComponentDescriptor`, `@IntoSet`, `@Inject` constructor; the
layout as a constant, per column its member name, shape (field or accessor), type and kind, which the processor reads
for components of earlier compilations; the value copy, reading the source through the component's own members);
`$Host$$method$$System` (final, the loop of §4.3 without stamps: one `$C$$Impl` per component parameter as a final
field, attached once per table and placed once per row, never a column lookup per entity; `$load()` before the call
and `$store()` after it for a component with fields, `$store()` skipped for `@Read`); `$Host$$Systems` (public final,
`@IntoSet(SystemContribution.class)`, `@Inject` constructor taking `Provider<Host>`, vision §4.1; `create` calls
`get()` once and passes the instance to every system it creates; Milestone 13 skips the call when the filters exclude
every member). Milestone 9 adds the `@EntityRef` flag to the layout constant and makes the write-back skip the target
field of relationship components; the value copy stays complete for every add.

## Usage examples

Components of both shapes, with several column kinds and a default (`byte`, `short`, `char` and `double` columns
appear in the processor tests and `FieldKindsBenchmark`):

```java
@Component
public interface Position {                 // accessor pairs: the faster shape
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

public enum Layer { WORLD, UI }            // a plain enum: the type of an enum column

@Component
public class Sprite {                       // fields: a plain class, copied around each call
    public Layer layer = Layer.WORLD;       // enum column, default from the constructor
    public String name = "";                // reference column
    public int frame;
    public boolean visible = true;
}

@Component
public class Target { public long entity; }   // another entity's handle; 0L for none
```

A user group (the shipped lifecycle arrives in Milestone 4) and per-entity systems:

```java
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Simulation {}

public final class Movement {                // the vision's host, reduced to move
    private final PhysicsSettings settings;  // an application service; used by the vision's friction

    @Inject
    public Movement(PhysicsSettings settings) {
        this.settings = settings;
    }

    @Simulation
    void move(Position position, @Read Velocity velocity, @Delta float delta) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }
}

public final class TargetCleanup {           // no @Inject constructor: inject's default factory
    @Simulation
    void forget(Target target, @EntityId long self, World world) {
        if (target.entity == self || !world.isAlive(target.entity)) {
            target.entity = 0L;              // 0L is never a live handle
        }
    }
}
```

Engine setup and the loop; `World` changes between ticks are immediate:

```java
try (var injector = Injector.create()) {
    var engine = injector.getInstance(Engine.class);
    var world = engine.world();
    var simulation = engine.systems(Simulation.class);
    var position = world.newValue(Position.class);   // a detached value of an interface component
    var velocity = world.newValue(Velocity.class);
    for (int i = 0; i < 10_000; i++) {
        position.x(i);
        velocity.dx(1);
        long entity = world.create();
        world.add(entity, position);         // copies the members; the instance is not kept
        world.add(entity, velocity);
    }
    while (running) {
        simulation.tick(delta);              // Movement.move, then TargetCleanup.forget (binary names)
        world.destroy(expired);              // between ticks: immediate, the index is recycled
    }
}
```

Hosts and other beans inject `World` directly (`Engine` only through `Provider<Engine>`, since it depends on them):

```java
@Singleton
public final class Spawner {
    private final World world;

    @Inject
    public Spawner(World world) { this.world = world; }

    public long spawn(Position at) { long e = world.create(); world.add(e, at); return e; }
}
```

Compile errors, reported on the offending element:

```java
public final class Broken {
    @Simulation void a(Position p, float delta) {}      // a primitive needs @Delta or @EntityId
    @Simulation void b(Position p, Position q) {}       // Position appears twice
    @Simulation @Logged void c(Position p) {}           // @Logged intercepts (inject): allocates per call
    @Simulation void d(@Read World world) {}            // @Read on a non-component; no component parameter
}

@Component public final class Mass { public float kg; }    // a final type
@Component public record Charge(float amount) {}          // a record (implicitly final)
@Component public interface Speed { float value(); }      // a getter without its setter
@Component public class Ammo { public final int max = 6; } // a final instance field
```

## Dependencies

None: this is the first milestone. The approved vision and the skeleton POMs are the starting point.

## Prerequisites from gaia and inject

**Used, present in the published jars.** gaia-processing 0.2.0: `StepProcessor`, `Step` (`annotations()`,
`metaAnnotations()` for `@GroupingAnnotation`, deferral by returning elements), `ProcessingContext`
(`annotationsAnnotatedWith` for the interception check, `annotation`, `methods`), `AnnotationReader`, `Diagnostics`,
`ProcessingException`, `GeneratedSources`, `JavaFile`, `ClassName.generatedName(String)` and
`ClassName.generatedName(ExecutableElement, String)` (both since 0.1.2), `MoreElements` (visibility, accessibility,
nesting, records), `MoreTypes`. gaia-processing-testing 0.2.0: `TestCompiler`, `Compilation`, `CompilationAssert`
(`hadErrorContaining(...).onLine(...)`, `hadNoWarnings()`, `generatedSourceFile`). gaia-core 0.2.0: `Preconditions`.
inject 0.2.0: `@Inject`, `@Singleton`, `@ExposeAs`, `@IntoSet`, `@Provides`, `@Default` (the 0.2.0 sources bind
defaults after contributions, so a `@Default` empty set loses to any `@IntoSet`), `Provider`, `Injector.create()`,
`Injector.builder().bind(...)`, `@InterceptingAnnotation` (runtime retention, so visible from class files);
inject-processor 0.2.0 has `PlanStage` default factories and depends on gaia-processing 0.2.0, the same version as
`ecs-processor`; inject-maven-plugin 0.2.0 has `register-factories`.

**Found missing during implementation and fixed in inject.** inject-processor 0.2.0 generated raw-typed factories
for `@Provides` methods returning a parameterized type, so the `@Default` empty `Set<ComponentDescriptor>` and
`Set<SystemContribution>` failed `-Xlint:all -Werror`. Fixed in inject (with three other processor bugs); at the
owner's request ecs depends on inject 0.2.1-SNAPSHOT until inject 0.2.1 is released, after which `inject.version`
is pinned to it.

**Missing.** None blocking. gaia-core 0.2.0 has no primitive-keyed map; table transitions need an allocation-free
`int`-to-`int` map, written in `be.imgn.ecs.internal` (open addressing). The class-to-id lookup uses a `ClassValue`
per `World`, mapping each runtime class (a user subclass or implementation included) to its nearest `@Component`
supertype once, allocation-free afterwards. Primitive maps would serve other projects too: a candidate for gaia,
not a prerequisite. Proposed API: `be.imgn.gaia.core.collect.IntIntMap` (mutable, open addressing, no boxing) with
`int get(int key)` (`NoSuchElementException` when absent), `int getOrDefault(int key, int defaultValue)`,
`void put(int key, int value)` and `int size()`; the ecs-internal class has this shape, so adopting the gaia one
later is a rename.

## Test requirements

- **Spike:** each shape checked against the idiomatic loop for identical results on a small world before measuring,
  W3's stamp columns included.
- **Processor** (`ecs-processor`, gaia-processing-testing, annotations declared in test sources): generated sources for
  each column kind, as a field and as an accessor pair; for an accessor interface, a field class, a mixed abstract class
  (fields and accessor pairs) and a component extending a non-component superclass with fields; for a private field and
  a package-private field of a supertype in another package (both through a `static final` `VarHandle` from
  `privateLookupIn`, no other reflection), for a `protected` accessor pair of a supertype in another package (the
  value copy through `static final` `MethodHandle`s from `privateLookupIn`, invoked with `invokeExact`), for a
  `transient` field (it gets a column) and a static field (none); for a field typed by a type variable of a generic
  supertype; for a component without a no-argument constructor (its only
  non-private one called with zero values); for raw and unbounded-wildcard member types (columns in the `List<?>[]`
  form), for parameterized, bounded-wildcard and generic-array member types (`List<Item>`, `List<? extends Item>`,
  `List<Item>[]`: one suppressed typed-view helper per such column and generated class, and no other `@SuppressWarnings`
  in any generated source), for `@Read`, `@Delta`, `@EntityId` and `World` parameters, and for a static nested host; the
  layout constant follows layout order (superclass chain from the topmost, interfaces depth-first, the component last;
  fields before accessor pairs; by name), and an accessor inherited along two paths is one column; `$store()` compares a
  reference field before writing it, and a reference setter stores without comparing (assertions on the generated
  source); every generated source compiles under `-Xlint:all,-processing -Werror` with no warning. A compile-error test,
  with message and line, for each check: `@Component` on a final class, a record, an enum or an annotation type; a
  generic, inner, local, anonymous, sealed or `private` component type; a component that extends or implements another
  component; an abstract method that is not an accessor pair; a getter without its setter, a setter without its getter;
  a final instance field; a member whose name starts with `$`; two stored members with the same name; a field of a
  supertype in another module; a `protected` accessor pair of a supertype in another module; a field typed by an
  unresolved type variable; several non-private constructors without a
  no-argument one, only private constructors, a constructor declaring checked exceptions; no stored member (until tags);
  a member whose type is not accessible from the component's package (a `private` member type of another class); a
  parameter that is not a component, `World`, `@Delta float` or `@EntityId long`; a primitive without
  `@Delta`/`@EntityId`; `@Delta` on a non-`float`, `@EntityId` on a non-`long`; either twice, or with `@Read`; `@Read`
  on a non-component; a `@Nullable` component (until Milestone 3); one component or `World` twice; no component
  parameter; a static, private, abstract or generic system method, a non-`void` one, one declaring checked exceptions;
  two group annotations on one method; an abstract, generic, inner or private host; an intercepting annotation on a
  system method or its class; a component from another compilation whose descriptor is missing (not compiled with
  `ecs-processor`).
- **Runtime unit tests** (`ecs`): handle packing; `0L` never issued; recycling; an index retired at generation
  2^31 − 1 (set through a package-private hook); stale handles rejected; swap-remove updates the moved entity's record
  and nulls the vacated reference cells; growth doubles and keeps capacity; reference columns keep the member's array
  type (the erasure for a parameterized member type) after creation and growth; a `List<Item>` field round-trips
  through `world.add` and a system; a repeated transition reuses the cached target; component ids independent of set
  iteration order; tables created before engine build matched at build, later ones on creation; `World` construction
  calls each descriptor's `newValue()` exactly once and keeps the result as the default instance; the `World`
  contracts of the API sketch (`has` with a non-component class included); `world.add` of a subclass or of a user's
  own implementation stores it as its component; a class that is two components at once is rejected with IAE;
  `newValue` returns the defaults and `world.add` of it stores them; engine build with empty sets; engine build
  fails, naming the component and the system, when a system uses a component whose descriptor is absent from the
  set; group order; an unknown key gives an empty group; re-entrant `tick`; `tick` with a negative, NaN or infinite
  delta throws IAE; a throwing system stops the tick, the throwable propagates unchanged and the next tick runs
  normally.
- **End-to-end** (`ecs-tests`): exact results of `move` and `forget` over several tables, and of systems over a field
  class with a private field and over a mixed abstract class (fields, accessor pairs, a concrete method using both, a
  non-component superclass with a field), so accessor interfaces, fields reached directly and through `VarHandle`s, and
  their mix all run through generated code; `@Read` fields are not written back; `newValue` of each shape holds the
  defaults (what the constructor produces, setters a constructor calls included; zeros for an interface), and
  `world.add` copies them; a component inheriting a `protected` accessor pair from a supertype in another package
  round-trips through `newValue`, `world.add` and a system; a constructor that throws on its zero-valued arguments fails
  engine build (zero-valued arguments: an `IllegalStateException` naming the component, with the exception as its cause
  and asking for a non-private no-argument constructor), both for a component a system uses and for one no system uses;
  `@EntityId` matches the created handles; ordering across hosts; the inject behaviours of §9 (factories for generated
  classes, a default factory for a host only a generated contribution depends on, `@Default` empty sets beside
  contributions), a `@Singleton` host shared with application code, `World` injected into a host, `Provider<Engine>` in
  a host; a host dependency replaced through an `Injector.builder()` override (§7.17), the system seeing the
  replacement; the interception compile error with a real inject intercepting annotation, through `TestCompiler` with
  both processors.
- **`ZeroAllocationTest`** (`ecs-tests`): reads `com.sun.management.ThreadMXBean.getCurrentThreadAllocatedBytes()`;
  fails (never passes vacuously) unless `isThreadAllocatedMemorySupported()` and `isThreadAllocatedMemoryEnabled()`
  are both true; asserts that two consecutive readings differ by 0; builds 10,000 entities over at least four
  tables and a group of `move` and `forget` (accessors and fields); warms up with 20,000 iterations of tick plus
  between-tick churn (destroy 100 entities, create 100 with recycled indices, `world.add` and `world.remove` on
  existing transitions); then expects exactly 0 bytes over 2,000 further iterations. Later milestones extend this
  test.
- **JMH smoke test** (`ecs-benchmarks`): a JUnit test running every benchmark through JMH's `Runner` with 0 forks, one
  100 ms iteration and the smallest entity count, failing on any benchmark error; part of `./mvnw verify`.
- **Benchmark allocation test** (`ecs-benchmarks`): as `SpikeAllocationTest` does, for every library benchmark
  workload and shape, the benchmark thread's allocated bytes over 2,000 operations after 20,000 of warm-up are exactly
  0, with the same support checks as `ZeroAllocationTest`.

## Acceptance criteria

### Functional

- `./mvnw verify` passes from a local repository holding no `ecs` artifact: Checkstyle, Spotless, Error Prone,
  NullAway and `-Xlint:all -Werror` included, on hand-written and generated code, which proves the reactor
  `ecs-processor` resolves on `annotationProcessorPaths`. If it cannot, that is a structural blocker raised at once.
- Every check of the processor has its compile-error test; every test of the section above passes.
- The spike's outcome is recorded: [milestone-1-spike](../benchmarks/milestone-1-spike.md) holds the numbers,
  [component-shapes](../decisions/component-shapes.md) amends
  [flyweight-components](../decisions/flyweight-components.md), [DECISIONS.md](../DECISIONS.md) and vision §10.1
  state the result, and [build-overrides](../decisions/build-overrides.md) states the suppression for the component
  classes with public fields.

### Performance

**Harness rules** for every milestone. Method names, all methods of a class over the same workload:

- A *single-shape* workload (every component it touches has one shape) runs with its components in each shape it
  measures (both, unless the benchmark states otherwise and why): per shape, a library method and a hand-written
  baseline of that shape (`accessor` and `accessorBaseline` for accessor components, `field` and `fieldBaseline` for
  field components), plus one `idiomaticBaseline`. Variants of a workload are `@Param`s, never other method names.
- A *mixed-shape* workload (it touches components of both shapes) has `library`, `shapeBaseline` (the hand-written
  loop with the structure the generated code has for each component's shape) and `idiomaticBaseline`.
- Exceptions: benchmarks with no hand-written equivalent (such as `WorldChurnBenchmark`), whose methods and ratios are
  stated with them, and the spike (`flyweight`, `accessor`, `idiomatic`).

Throughput mode, one operation = one tick; `@Fork(3)` with `-Xms2g -Xmx2g -XX:+AlwaysPreTouch`, 5 warm-up and 5
measurement iterations of 1 s, fixed in the class; JDK 25, G1. Baselines use arrays of the same lengths and element
types; each shape baseline (`accessorBaseline`, `fieldBaseline`, `shapeBaseline`) reproduces §4.3 exactly for each
component's shape (a final implementation class holding the column arrays and the row, attached per table and placed
per row; for fields, the copy into the instance before the call and the write-back after it; a monomorphic host call),
the idiomatic one indexes the arrays directly. Gates are set against the baseline of the same shape (`accessor` /
`accessorBaseline`, `field` / `fieldBaseline`, `library` / `shapeBaseline`); the ratios to `idiomaticBaseline` and,
for a single-shape workload measured in both shapes, `accessor` / `field` are reported.
A ratio is mean score / mean score. Its relative error is √((e₁/s₁)² +
(e₂/s₂)²), where s is a score and e its JMH error (the half-width of JMH's 99.9 % confidence interval); a weighted
geometric mean of ratios has the relative error √(Σ (wᵢ·εᵢ)²) over the ratios' relative errors εᵢ and
weights wᵢ. When a ratio misses its threshold by less than its error, the benchmark is rerun once and the rerun
decides. Every library workload allocates nothing in steady state, verified exactly per thread by the benchmark
allocation test above, as `SpikeAllocationTest` does; JMH's `-prof gc` counts every thread, its own included, so it
is not a criterion. Thresholds gate on the aarch64 development machine; results from other machines are reported
without a gate. Results are reported with JVM, CPU, core count and OS.

- **Vectorizing hardware** (vision §8.5): whenever an x86-64 machine with AVX2 or wider is measured (the spike's,
  when available), every benchmark's library / `idiomaticBaseline` ratios and its `accessor` / `field` ratio are
  reported for it separately from the aarch64 ones, at every milestone's code review; a run is never skipped because
  the ratios happen to agree.
- **Noise rule**: scores taken in different sessions drift by several percent (heat, turbo), so a gate comparing two
  builds, or two sessions, is never finer than 0.95, and is measured only by the non-regression protocol below.
- **Non-regression**: a benchmark that must not regress against the build before a milestone runs both builds in one
  session on the gating machine, their forks alternating (three each); gate: after / before ≥ 0.95, with the ratio
  error and the rerun rule above. Every milestone that states a non-regression gate uses this rule.

**Spike** (`spike.ComponentModelSpike`, methods `flyweight`, `accessor`, `idiomatic`). The accessor shape: the
component is an interface (`float x(); void x(float x);`), implemented by a final cursor class holding the column
arrays and a `row` field, set per table and per row before the host call. Workloads, each at 10k, 100k and 1M entities
in total, in one table except W3:

- **W1 small, all fields**: `move(Position, @Read Velocity, @Delta float)`, two `float` fields each: the common case.
- **W2 wide, one field**: `@Read Wide` (16 `float` fields) of which one is read, writing a one-field component: the
  per-field cost.
- **W3 tracked writes**: W1 over two equal tables, `Position` tracked in one. Flyweights run both loop variants (bit
  compare, stamp on change); accessors use a stamping cursor class beside the plain one, so their call sites see two
  receivers.
- **W4 large system**: W1 with the host method under `@CompilerControl(DONT_INLINE)`.

In every workload the accessor benchmark loads the plain cursor, the stamping cursor and a third implementation of
each component interface (a value-holder class) before measuring, as a real engine would, so class-hierarchy analysis
cannot devirtualize the accessor calls without a type guard; W3 also passes two receivers through the same call
sites.

**Decision rule** (the owner's criterion: the more performant model, with no margin for either). For each machine and
each of the 12 cells, r = accessor score / flyweight score, with its interval from the harness rules' error. A
shape that allocates in any cell (`SpikeAllocationTest`: the benchmark thread's bytes, exactly; the owner's choice at
the spike gate over JMH's `-prof gc`, which counts JMH's own threads) is fixed or, failing that, disqualified; if both
are disqualified, the numbers go to the owner at a gate. The workloads are
weighted by how common their shape is in a game loop: W1 0.4, W3 0.2, W4 0.2, W2 0.2 (wide components read partially are
discouraged by vision §7.2, so W2 alone cannot decide), the three sizes of a workload sharing its weight equally. G =
weighted geometric mean of the 12 ratios, with its interval propagated from the cells'. On that machine, accessors win
if G's interval lies above 1, flyweights win if it lies below 1, and anything else is inconclusive; so is a result
where the W1 cells (the common case) favour the shape that loses G, beyond their intervals. Two machines are
measured: the aarch64 development machine and an x86-64 machine with AVX2 or wider, where vectorization favours
accessors most; each result states JVM, CPU, core count, OS and any virtualization layer. If both give the same winner,
it is adopted. If they differ, a result is inconclusive, or no x86-64 machine is available (the record then says that
case is unmeasured), the numbers go to the owner at a gate. Ratios to `idiomatic` are reported for both shapes.
Outcome ([milestone-1-spike](../benchmarks/milestone-1-spike.md)): accessors win on aarch64 (G = 3.44), x86-64 is
unmeasured, and the owner decided components of any shape at the gate
([component-shapes](../decisions/component-shapes.md)). The vision, the records and Milestones 1–3 follow that
decision; Milestones 4–13 (several hard-code flyweight shapes) are revised before their plans are written.

**Library benchmarks** (thresholds: `accessor` / `accessorBaseline` and `field` / `fieldBaseline`, each; ratios to
`idiomaticBaseline` and `accessor` / `field` reported). All are single-shape; each runs in both shapes except where
stated:

- **`IterationBenchmark`**: W1's `move` over 10k / 100k / 1M entities in one table. Threshold ≥ 0.90 / 0.95 / 0.95.
- **`FragmentationBenchmark`**: `move` over 100k / 1M entities spread evenly over 64 tables (six one-`byte` marker
  components). Threshold ≥ 0.90.
- **`FieldKindsBenchmark`**: `MIXED`, one member of each primitive type, an enum and a `String`, numbers updated and
  references unchanged; `WIDE`, workload W2; 100k / 1M. Threshold ≥ 0.95.
- **`EntityIdBenchmark`**: `forget` (`Target`, `@EntityId long`, `World`) over 100k / 1M entities in one table, a
  quarter of the targets dead; the baselines read the same entities column and call `isAlive` through the same `World`
  instance. Threshold ≥ 0.95.
- **`GroupOverheadBenchmark`**: 64 `move`-shaped systems (8 hosts × 8) over 100 entities, plus 15 empty matching
  tables left by churn; accessor shape only, since it measures dispatch and empty-table skipping, not the shape: the
  baseline calls 64 hand-written loop classes through one abstract method, each walking the same 16 tables (15 of them
  empty), so the ratio includes skipping empty tables. Threshold ≥ 0.90.
- **`WorldChurnBenchmark`**: between ticks, 100k entities; per operation, destroy one entity, create one, two
  `world.add`. One method, `generic`; no ratio (no hand-written equivalent): throughput reported.

Engine build and injector creation are setup (§8.6): no throughput criterion; their time for the `ecs-tests` fixture
is reported. The exact zero-allocation criteria are `ZeroAllocationTest` and the benchmark allocation test above.
