# Milestone 1: Thin end-to-end slice

A user component and a user system go through `ecs-processor` and `inject-processor`, the engine is wired by inject,
and `tick` runs the generated loop over archetype tables, with the JMH harness measuring it. The milestone opens with
the component-model spike of vision §10.1, which decided how components are written before any code was generated:
interfaces of accessors, implemented by generated views ([accessor-components](../decisions/accessor-components.md);
this document was revised for them at the spike gate).

## Scope

1. **Component-model spike** (§10.1, done): hand-written loops in the exact shape each model would generate, the
   workloads, the decision rule and the record updates below. Accessors won on aarch64 and the owner adopted them
   ([accessor-components](../decisions/accessor-components.md),
   [milestone-1-spike](../benchmarks/milestone-1-spike.md)).
2. **Build** (§5, §10.5, [build-overrides](../decisions/build-overrides.md)): module dependencies,
   `-Xlint:-processing` and processor paths appended and reactor `ecs-processor` on `annotationProcessorPaths`
   verified (done in step 1); left for the implementation steps: `ecs`'s suppressions file with `GeneratedSystem`'s
   `VisibilityModifier`, the `ecs-benchmarks` patterns narrowed to the spike, the `ecs-tests` suppressions file
   removed, and `ecs-tests`' `Position` and `Component`'s Javadoc rewritten for interfaces.
3. **`@Component` interfaces** (§3.2, §4.1): one column per property, for all eight primitive types, enums and other
   references; a descriptor (`$C$$Component`, contributed with `@IntoSet`) and two views (`$C$$View` reading and
   writing, `$C$$ReadView` whose setters throw `UnsupportedOperationException`); the optional `@Defaults` method, run
   once per world on a view of the component's defaults row when the world is built, and the check that every
   reference property not declared `@Nullable` is non-null after it. Columns follow the getters' declaration order. A
   property of a parameterized type (`List<Item>`) gets its typed column view through a suppressed one-line helper;
   raw types are rejected (see *Component property types and declaration* below).
4. **Storage** (§6, [entity-handles](../decisions/entity-handles.md)): archetype SoA tables, dense rows with
   swap-remove, entity records, handles with a 32-bit index and a 31-bit generation, index recycling and retiring,
   cached table transitions, matching of tables against systems with bit sets.
5. **`World` between ticks** (§3.2 engine setup, §7.17): immediate `create`, `destroy`, `add(entity, Class)` (a view on
   the new row, holding the defaults), `remove`, `has`, `isAlive`, `entityCount`.
6. **Per-entity systems** (§3.2 parameter table, system kinds): component parameters (views; read views with
   `@Read`), `@Delta float`, `@EntityId long`, `World`; generated system classes (§4.3, untracked tables) and
   `$Host$$Systems` contributions (§4.1).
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
11. **Measurement** (§8, [benchmark-gates](../decisions/benchmark-gates.md)): the `ecs-benchmarks` JMH harness with both
    baselines, the benchmarks below, a smoke test, and the exact zero-allocation tests: `ZeroAllocationTest` in
    `ecs-tests` and `BenchmarkAllocationTest` in `ecs-benchmarks`.

## Non-goals

- `Commands`, `Store<C>`, provisional handles, `@Flush`, `World` structural calls throwing during a tick, overwriting
  a component already present, tags, `World.trim()`: Milestone 2. Until then, structural `World` calls from a running
  system are unsupported (documented), and adding a component the entity already has throws.
- Aspects, `@Nullable` components, `Query`, cursors: Milestone 3.
- No-entity and interval systems, the unique-name check, `@Before`/`@After`, phases, the shipped `@Update`/`@Render`
  lifecycle, retention checks: Milestone 4. Until then a system needs at least one component parameter.
- `SystemHandle<H>`, `engine.system`, `@Standalone`: Milestone 5. Provided values: Milestone 6. Change detection,
  `$C$$TrackedView` and stamping: Milestone 7 (the spike measured stamping by hand only). Observers: Milestone 8.
- `ecs-processor` on the processor path of `ecs` itself: Milestone 4. `@EntityRef`, getter-only relationship targets
  and `ChildOf`: Milestone 9. Templates: Milestone 10.
- Worker threads, `Engine.close()` and `@PreDestroy`, access declarations: Milestone 11; the `parallel` element of
  `@GroupingAnnotation` is declared in Milestone 4 and read in Milestone 11. Codecs, `@Component(serialized)` and
  `@NotSerialized`: Milestone 12. Layout hashes, conditions copied onto contributions, `EngineConfig` filters,
  `ecs-testing`: Milestone 13.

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
  goal or by hand, whichever the plan finds works with `inject-processor` 0.1.1.
- **`ecs-tests`**: depends on `ecs`; test scope `ecs-processor`, `inject-processor`, `gaia-processing-testing`, JUnit,
  AssertJ. Both processors on the processor path (`ecs-processor` from the reactor). Components and group annotations
  in `src/main/java`, hosts in `src/test/java`, so separate compilation is exercised from the start.
- **`ecs-benchmarks`**: depends on `ecs`, `jmh-core`; test scope JUnit, AssertJ (the smoke test); `ecs-processor`,
  `inject-processor` and `jmh-generator-annprocess` on the processor path; an `exec-maven-plugin` execution (managed
  by the parent) running `org.openjdk.jmh.Main` on the module's class path. Benchmark state fields are initialized at
  their declaration and replaced in `@Setup`, so NullAway needs no option. The spike landed first: JMH's generated
  sources pass `-Xlint:all -Werror` with no exclusion.
- **Checkstyle** ([build-overrides](../decisions/build-overrides.md)): `ecs-benchmarks` keeps a module-level
  suppressions file restating the parent's entries and adding `VisibilityModifier` for the spike's flyweight
  classes (`[\\/]src[\\/]main[\\/].*[\\/]spike[\\/]components[\\/][^\\/]+\.java$`) and `ParameterNumber` for the
  spike package (`[\\/]src[\\/]main[\\/].*[\\/]spike[\\/][^\\/]+\.java$`); `ecs` suppresses `VisibilityModifier` for
  `spi/GeneratedSystem.java` alone. `ecs-tests` needs no suppression (components are interfaces): the file added for
  flyweights before the spike gate is removed.
- **`ecs-testing`**: untouched.

## API sketch

```java
// be.imgn.ecs
@Retention(CLASS) @Target(TYPE) public @interface Component {}        // on interfaces only
@Retention(CLASS) @Target(METHOD) public @interface Defaults {}        // on one default method of a component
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
    <C> C add(long entity, Class<C> component);     // the defaults, and the world's view on the new row, valid until
                                                    // the next call on this world; IAE if not alive, not a
                                                    // component, or present
    void remove(long entity, Class<?> component);  // IAE if not alive or not a component; absent: no effect
    boolean has(long entity, Class<?> component);  // false for a dead or stale handle; IAE if not a component
    boolean isAlive(long entity);
    int entityCount();
}
public final class EngineConfig {
    public static EngineConfig defaults();          // later milestones add options returning modified copies
}

// be.imgn.ecs.spi (generated code only; non-generic so @IntoSet keys are plain Set<X>)
public abstract class ComponentDescriptor {
    protected ComponentDescriptor(Class<?> type, String[] properties, ColumnKind[] columns,
                                  boolean[] nonNull);  // per column: the property name, its kind, whether a
                                                       // reference property must be non-null after @Defaults
    public abstract void defaults(Table defaults);     // runs @Defaults on a view of row 0 (nothing without one)
    public abstract ComponentView newView();           // a $C$$View; the World creates one per component at its
                                                       // build and reuses it for every World.add
    public abstract Object[] newReferenceColumn(int column, int capacity);  // new String[capacity], new Layer[...]
    // Milestone 2 adds newStore(...); Milestone 12 serialized(), serializedProperties(), enumConstants(column),
    // writeColumns and readColumns; Milestone 13 layoutHash(); Milestone 9 a second constructor,
    // entityRef(column), relationTarget() and onTargetDestroyed()
}
public abstract class ComponentView {                  // every generated view extends it; its member names are
    protected ComponentView();                         // reserved: no property may clash with them
    public abstract void attachView(Table table, int column);  // takes one array per property; column: the first
    public abstract void pointAt(int row);
}   // Milestone 3 makes attachView final: it records the table's Columns holder and calls a generated
    // attachColumns(Columns, int); Milestone 7 adds the tracked view's touched flag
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

The runtime creates every reference column through `newReferenceColumn`, so its runtime type is the property's type
and the cast in generated code holds; growth with `Arrays.copyOf` keeps that type.

**Defaults.** Building the `World` gives each component a private one-row defaults table (not a table of the world:
never matched, never counted), runs `defaults` on it, then checks every column flagged `nonNull` and fails, naming
the component and the property, if one holds `null` (always the case without `@Defaults`). Every add copies the
defaults row into the new row with one `System.arraycopy` per column, so reference defaults are shared by every
component created from them (documented: they should be immutable). Building the `World` also creates one view per
component with `newView()`; `World.add` attaches it to the new row and returns it through `component.cast(view)`, a
checked cast, so no unchecked conversion is needed and no add allocates.

**Component property types and declaration** (vision §3.2, §10.5,
[accessor-components](../decisions/accessor-components.md), [build-overrides](../decisions/build-overrides.md)):

- *A property whose type is not reifiable* (JLS §4.7: `List<Item>`, `List<? extends Item>`, `List<Item>[]`) is
  accepted. Its column is created as an array of the erasure (`new List<?>[capacity]`, `new List<?>[][capacity]`),
  and each generated view of it gets its typed view of the column through one private static helper,
  `@SuppressWarnings("unchecked") private static List<Item>[] items(Object[] column) { return (List<Item>[]) column; }`,
  the only suppressed statement in generated code. The cast is sound because only generated code stores into the
  column, from the typed setter. It costs one `checkcast` against the erasure per table change, like any reference
  column, and C2 inlines the helper. A property of type `Object` has an `Object[]` column, taken from
  `table.references(c)` without a cast, which javac would report as redundant.
- *A raw type* anywhere in a property type (`List`, `List<List>`, `List[]`) is a compile error naming the property:
  the view must override the user's raw setter with the same raw parameter type, which javac reports under
  `[rawtypes]`. A type variable cannot occur: generic components and generic accessors are rejected.
- *A superinterface* is a compile error: inherited accessors may come from another compilation, and the column layout
  would depend on another type. Default methods that call accessors cover shared behaviour.
- *Methods that are not properties*: default, static and private methods are allowed and generate nothing; an
  abstract method that is not one half of a property is a compile error.
- *Reserved names*: a property named after a public or protected method of `Object` (`hashCode`, `toString`,
  `equals`, `clone`, `finalize`, `getClass`, `notify`, `notifyAll`, `wait`), or whose getter or setter would be
  override-equivalent to a `ComponentView` member (`attachView`, `pointAt`; later milestones extend the list), is a
  compile error naming the property.
- *Accessor shape*: a `throws` clause, a varargs setter or a getter whose return type is annotated `@Nullable` on a
  primitive is a compile error.
- *Nullness*: jspecify's `@Nullable` (`org.jspecify.annotations.Nullable`) on the getter's return type, at the top
  level of the type (`String @Nullable []` is a nullable array; `@Nullable String[]` is a non-null array of nullable
  elements), makes a reference property nullable; it is a type annotation, read with javac's API from the return
  type. The setter parameter's top-level nullness must agree with the getter's (compile error otherwise). `@EntityRef`
  and `@NotSerialized` (later milestones) also go on the getter.
- *Deprecation*: the generated overrides of a `@Deprecated` accessor, and the generated classes of a `@Deprecated`
  component, carry `@Deprecated` too, so javac reports nothing; `@Deprecated(forRemoval = true)` on an accessor or a
  component is a compile error, since javac reports `[removal]` even on a deprecated override.
- *Generated public classes* declare their constructors explicitly, so a component in an exported package raises no
  `missing-explicit-ctor` warning.

`World`, `Engine` and `SystemGroup` are plain interfaces; nothing requires sealing them. (Sealed types whose
implementations sit in an internal package are fine: `ecs` is compiled as a named module, and the JVM accepts public
permitted subclasses in another package of the same run-time module, the unnamed one included.)

**Generated:** `$C$$Component` (public final, extends `ComponentDescriptor`, `@IntoSet`, `@Inject` constructor);
`$C$$View` and `$C$$ReadView` (public final, extend `ComponentView`, implement `C`; one field per column array, an
`int row`, a public no-argument constructor; a getter returns `column[row]`, a setter stores `column[row] = value`, a
read view's setter throws `UnsupportedOperationException` naming the component and the property);
`$Host$$method$$System` (final, the loop of §4.3 without stamps, one view per component parameter as a final field,
views attached once per table and re-pointed once per row, never a column lookup per entity); `$Host$$Systems`
(public final, `@IntoSet(SystemContribution.class)`, `@Inject` constructor taking `Provider<Host>`, vision §4.1;
`create` calls `get()` once and passes the instance to every system it creates; Milestone 13 skips the call when the
filters exclude every member). Milestone 7 adds `$C$$TrackedView`; Milestone 9 the getter-only target of relationship
components.

## Usage examples

Components, with several column kinds, a helper and defaults (`byte`, `short`, `char` and `double` columns appear in
the processor tests and `PropertyKindsBenchmark`):

```java
@Component
public interface Position {
    float x();
    void x(float x);
    float y();
    void y(float y);

    default void translate(float dx, float dy) {   // a helper, not a property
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

public enum Layer { WORLD, UI }            // a plain enum: the type of an enum column

@Component
public interface Sprite {
    Layer layer();                          // enum column
    void layer(Layer layer);
    String name();                          // reference column, non-null: @Defaults must set it
    void name(String name);
    int frame();
    void frame(int frame);
    boolean visible();
    void visible(boolean visible);

    @Defaults                               // run once per world; every new Sprite starts from these values
    default void defaults() {
        layer(Layer.WORLD);
        name("");
        visible(true);
    }
}

@Component
public interface Target {                   // another entity's handle; 0L for none
    long entity();
    void entity(long entity);
}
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
        position.translate(velocity.dx() * delta, velocity.dy() * delta);
    }
}

public final class TargetCleanup {           // no @Inject constructor: inject's default factory
    @Simulation
    void forget(Target target, @EntityId long self, World world) {
        if (target.entity() == self || !world.isAlive(target.entity())) {
            target.entity(0L);               // 0L is never a live handle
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
    for (int i = 0; i < 10_000; i++) {
        long entity = world.create();
        world.add(entity, Position.class).x(i);   // a view on the new row, valid until the next World call
        world.add(entity, Velocity.class).dx(1);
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

    public long spawn(float x, float y) {
        long entity = world.create();
        var position = world.add(entity, Position.class);
        position.x(x);
        position.y(y);
        return entity;
    }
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

@Component
public interface Half {
    float x();                                          // a getter without its setter
}

@Component
public interface Mixed {
    float x();
    void x(double x);                                   // getter and setter of different types
}

@Component
public final class Old { public float x; }              // a class: components are interfaces
```

## Dependencies

None: this is the first milestone. The approved vision and the skeleton POMs are the starting point.

## Prerequisites from gaia and inject

**Used, present in the published jars.** gaia-processing 0.1.2: `StepProcessor`, `Step` (`annotations()`,
`metaAnnotations()` for `@GroupingAnnotation`, deferral by returning elements), `ProcessingContext`
(`annotationsAnnotatedWith` for the interception check, `annotation`, `methods`), `AnnotationReader`, `Diagnostics`,
`ProcessingException`, `GeneratedSources`, `JavaFile`, `ClassName.generatedName(String)` and
`ClassName.generatedName(ExecutableElement, String)` (both since 0.1.2), `MoreElements` (visibility, accessibility,
nesting, records), `MoreTypes`. gaia-processing-testing 0.1.2: `TestCompiler`, `Compilation`, `CompilationAssert`
(`hadErrorContaining(...).onLine(...)`, `hadNoWarnings()`, `generatedSourceFile`). gaia-core 0.1.2: `Preconditions`.
inject 0.1.1: `@Inject`, `@Singleton`, `@ExposeAs`, `@IntoSet`, `@Provides`, `@Default` (the 0.1.1 sources bind
defaults after contributions, so a `@Default` empty set loses to any `@IntoSet`), `Provider`, `Injector.create()`,
`Injector.builder().bind(...)`, `@InterceptingAnnotation` (runtime retention, so visible from class files);
inject-processor 0.1.1 has `PlanStage` default factories and depends on gaia-processing 0.1.2, the same version as
`ecs-processor`; inject-maven-plugin 0.1.1 has `register-factories`.

**Missing.** None blocking. gaia-core 0.1.2 has no primitive-keyed map; table transitions need an allocation-free
`int`-to-`int` map, written in `be.imgn.ecs.internal` (open addressing). The class-to-id lookup uses a `ClassValue`
per `World`, allocation-free once computed. Primitive maps would serve other projects too: a candidate for gaia,
not a prerequisite. Proposed API: `be.imgn.gaia.core.collect.IntIntMap` (mutable, open addressing, no boxing) with
`int get(int key)` (`NoSuchElementException` when absent), `int getOrDefault(int key, int defaultValue)`,
`void put(int key, int value)` and `int size()`; the ecs-internal class has this shape, so adopting the gaia one
later is a rename.

## Test requirements

- **Spike** (done): each shape checked against the idiomatic loop for identical results on a small world before
  measuring, W3's stamp columns included; each shape's exact allocation per tick (`SpikeAllocationTest`).
- **Processor** (`ecs-processor`, gaia-processing-testing, annotations declared in test sources): generated sources for
  each column kind, for an unbounded-wildcard property type (`List<?>`), for parameterized, bounded-wildcard and
  generic-array property types (`List<Item>`, `List<? extends Item>`, `List<Item>[]`: one suppressed typed-view helper
  per such column and generated class, and no other `@SuppressWarnings` in any generated source), for an `Object`
  property (no cast), for a component with default, static and private methods (no code generated for them), for
  `@Defaults`, for a `@Deprecated` accessor and a `@Deprecated` component (`@Deprecated` on the generated overrides and
  classes), for `@Read`, `@Delta`, `@EntityId` and `World` parameters, and for a static nested host and a nested
  component in an exported package (explicit constructors); a read view's setters throw (assertion on the generated
  source); the descriptor's property and column order follows the getters' declaration order when setters come first and
  getters are not in alphabetical order; its `nonNull` flags for a plain reference, an `@Nullable` one, `String
  @Nullable []` and `@Nullable String[]`; every generated source compiles under `-Xlint:all,-processing -Werror` with no
  warning. A compile-error test, with message and line, for each check: `@Component` on a class, enum, record or
  annotation; a generic, sealed or local interface; a component not accessible from the top level of its package (a
  `private` nested interface); a superinterface; no property (until tags); an abstract method that is no half of a
  property (two parameters, a `void` getter, a setter returning a value, a generic method); a getter without its setter
  or a setter without its getter (until Milestone 9's relationship targets); getter and setter of different types; a raw
  type at the top of a property type, nested (`List<List>`) and in an array (`List[]`); a property named after an
  `Object` method (`int hashCode()` with `void hashCode(int)`, `String toString()` with its setter) and one clashing
  with a `ComponentView` member (`int pointAt()` with `void pointAt(int)`); a `throws` clause on an accessor; a varargs
  setter; `@Nullable` on a primitive getter; setter nullness disagreeing with the getter's; `@Deprecated(forRemoval =
  true)` on an accessor and on a component; a property type not accessible from the component's package (a `private`
  member type); `@Defaults` on an abstract, static or private method, on one with parameters or a return value, twice in
  one component, or outside a component (the component step also handles `be.imgn.ecs.Defaults` to find it); at a
  system, a component parameter whose interface is not accessible from the host's package; a parameter that is not a
  component, `World`, `@Delta float` or `@EntityId long`; a primitive without `@Delta`/`@EntityId`; `@Delta` on a
  non-`float`, `@EntityId` on a non-`long`; either twice, or with `@Read`; `@Read` on a non-component; a `@Nullable`
  component (until Milestone 3); one component or `World` twice; no component parameter; a static, private, abstract or
  generic system method, a non-`void` one, one declaring checked exceptions; two group annotations on one method; an
  abstract, generic, inner or private host; an intercepting annotation on a system method or its class; a component from
  another compilation whose descriptor is missing (not compiled with `ecs-processor`).
- **Runtime unit tests** (`ecs`): handle packing; `0L` never issued; recycling; an index retired at generation
  2^31 − 1 (set through a package-private hook); stale handles rejected; swap-remove updates the moved entity's record
  and nulls the vacated reference cells; growth doubles and keeps capacity; reference columns keep the property's array
  type (the erasure for a parameterized property type) after creation and growth; a `List<Item>` property round-trips
  through `world.add` and a system; a repeated transition reuses the cached target; component ids independent of set
  iteration order; tables created before engine build matched at build, later ones on creation; the `World`
  contracts of the API sketch (`has` with a non-component class included); the view `world.add` returns holds the
  defaults (the zero values without `@Defaults`, the values `@Defaults` set with it), writes through it reach the
  row, and the next `World` call re-points it; two adds share a reference default's instance; `@Defaults` runs once
  per world; world build fails, naming the component
  and the property, when a non-`@Nullable` reference property is `null` after `@Defaults` (or has no `@Defaults`), and
  succeeds when the property is `@Nullable`; engine build with empty sets; engine build fails, naming the component and
  the system, when a system uses a component whose descriptor is absent from the set; group order; an unknown key
  gives an empty group; re-entrant `tick`; `tick` with a negative, NaN or infinite delta throws IAE; a throwing system
  stops the tick, the throwable propagates unchanged and the next tick runs normally.
- **End-to-end** (`ecs-tests`): exact results of `move` and `forget` over several tables; a setter called on a `@Read`
  view throws `UnsupportedOperationException` naming the component and the property, and the row is unchanged;
  `@EntityId` matches the created handles; ordering across hosts; the inject behaviours of §9 (factories for generated
  classes, a default factory for a host only a generated contribution depends on, `@Default` empty sets beside
  contributions), a `@Singleton` host shared with application code, `World` injected into a host, `Provider<Engine>`
  in a host; a host dependency replaced through an `Injector.builder()` override (§7.17), the system seeing the
  replacement; the interception compile error with a real inject intercepting annotation, through `TestCompiler` with
  both processors.
- **`ZeroAllocationTest`** (`ecs-tests`): reads `com.sun.management.ThreadMXBean.getCurrentThreadAllocatedBytes()`;
  fails (never passes vacuously) unless `isThreadAllocatedMemorySupported()` and `isThreadAllocatedMemoryEnabled()`
  are both true; asserts that two consecutive readings differ by 0; builds 10,000 entities over at least four
  tables and a group of `move` and `forget`; warms up with 20,000 iterations of tick plus between-tick churn
  (destroy 100 entities, create 100 with recycled indices, `world.add` with values set through the returned view and
  `world.remove` on existing transitions); then expects exactly 0 bytes over 2,000 further iterations. Later
  milestones extend this test.
- **`BenchmarkAllocationTest`** (`ecs-benchmarks`, [benchmark-gates](../decisions/benchmark-gates.md)): for every
  library benchmark and every `@Param` combination at the smallest entity count, builds the benchmark's state as its
  `@Setup` does, runs each library method (`library`, or the methods stated for a benchmark without baselines, such
as `WorldChurnBenchmark`'s) 20,000 times on the test thread, then expects exactly 0 bytes over 2,000
  further operations, with the same counter and the same never-vacuous checks as `ZeroAllocationTest`. Later
  milestones' benchmarks join it.
- **JMH smoke test** (`ecs-benchmarks`): a JUnit test running every benchmark through JMH's `Runner` with 0 forks, one
  100 ms iteration and the smallest entity count, failing on any benchmark error; part of `./mvnw verify`.

## Acceptance criteria

### Functional

- `./mvnw verify` passes from a local repository holding no `ecs` artifact: Checkstyle, Spotless, Error Prone,
  NullAway and `-Xlint:all -Werror` included, on hand-written and generated code, which proves the reactor
  `ecs-processor` resolves on `annotationProcessorPaths`. If it cannot, that is a structural blocker raised at once.
- Every check of the processor has its compile-error test; every test of the section above passes.
- The spike's outcome is recorded (done at the spike gate): [accessor-components](../decisions/accessor-components.md)
  supersedes [flyweight-components](../decisions/flyweight-components.md) with the numbers,
  [DECISIONS.md](../DECISIONS.md) and vision §10.1 state the result, and
  [build-overrides](../decisions/build-overrides.md) states which suppressions remain.

### Performance

**Harness rules** for every milestone ([benchmark-gates](../decisions/benchmark-gates.md)): each benchmark class has
`library`, `accessorBaseline` and `idiomaticBaseline` methods over the same workload, except benchmarks with no
hand-written equivalent (such as `WorldChurnBenchmark`), whose methods and ratios are stated with them, and the spike
(`flyweight`, `accessor`, `idiomatic`); throughput mode, one operation = one tick; `@Fork(3)` with `-Xms2g -Xmx2g
-XX:+AlwaysPreTouch`, 5 warm-up and 5 measurement iterations of 1 s, fixed in the class; JDK 25, G1. Baselines use
arrays of the same lengths and element types; the accessor baseline reproduces §4.3 exactly (hand-written final view
classes implementing the same interfaces, attached per table from a table-like holder as `attachView(Table, int)` does,
never from one parameter per array, and re-pointed per row, a monomorphic host call), the idiomatic one indexes the
arrays directly. Like the spike, every benchmark loads at least three implementations of each component interface it
uses before measuring (`$C$$View`, `$C$$ReadView` and the baseline's view), each through call sites of its own, never
through the measured host methods (as the spike's `Implementors`), so class-hierarchy analysis cannot devirtualize the
accessor calls without a type guard, as in a real application. A ratio is mean score / mean score. Its relative error is
√((e₁/s₁)² + (e₂/s₂)²), where s is a score and e its JMH error (the half-width of JMH's 99.9 % confidence interval); a
weighted geometric mean of ratios has the relative error √(Σ (wᵢ·εᵢ)²) over the ratios' relative errors εᵢ and weights
wᵢ. When a ratio misses its threshold by less than its error, the benchmark is rerun once and the rerun decides. Every
library method allocates exactly 0 bytes per operation in steady state, as `BenchmarkAllocationTest` checks;
`gc.alloc.rate.norm` from `-prof gc` is reported, not gated (it counts JMH's own threads too). Thresholds gate on the
aarch64 development machine; results from other machines are reported without a gate. Results are reported with JVM,
CPU, core count and OS.

- **Vectorizing hardware** (vision §8.5): whenever an x86-64 machine with AVX2 or wider is measured (the spike's,
  when available), every benchmark's `library` / `idiomaticBaseline` ratio is reported for it separately from the
  aarch64 one, at every milestone's code review; a run is never skipped because the two ratios happen to agree.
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
shape with `gc.alloc.rate.norm` ≥ 0.01 B/op in any cell is fixed or, failing that, disqualified; if both are
disqualified, the numbers go to the owner at a gate. The workloads are
weighted by how common their shape is in a game loop: W1 0.4, W3 0.2, W4 0.2, W2 0.2 (wide components read partially are
discouraged by vision §7.2, so W2 alone cannot decide), the three sizes of a workload sharing its weight equally. G =
weighted geometric mean of the 12 ratios, with its interval propagated from the cells'. On that machine, accessors win
if G's interval lies above 1, flyweights win if it lies below 1, and anything else is inconclusive; so is a result
where the W1 cells (the common case) favour the shape that loses G, beyond their intervals. Two machines are
measured: the aarch64 development machine and an x86-64 machine with AVX2 or wider, where vectorization favours
accessors most; each result states JVM, CPU, core count, OS and any virtualization layer. If both give the same winner,
it is adopted. If they differ, a result is inconclusive, or no x86-64 machine is available (the record then says that
case is unmeasured), the numbers go to the owner at a gate. Ratios to `idiomatic` are reported for both shapes. If
flyweights win, the milestone continues and the numbers are part of its code review; if accessors win, the vision, the
records and Milestones 1–3 are revised at the spike's gate, where the work stops before any code generation, and
Milestones 4–13 (several hard-code flyweight shapes) are revised before their plans are written.

**Outcome** (spike gate, [milestone-1-spike](../benchmarks/milestone-1-spike.md)): on aarch64, G = 3.44 (interval
[3.27, 3.61]) and no W1 cell favours flyweights: accessors win. x86-64 was unmeasured; the owner decided on the
aarch64 result alone and adopted accessors. The allocation rule was applied by `SpikeAllocationTest`'s exact count
(0 bytes for every shape and workload), since `-prof gc` cannot resolve 0.01 B/op for slow cells; the owner made the
exact count the allocation gate of every benchmark ([benchmark-gates](../decisions/benchmark-gates.md)).

**Library benchmarks** (thresholds: `library` / `accessorBaseline`; `library` / `idiomaticBaseline` reported):

- **`IterationBenchmark`**: W1's `move` over 10k / 100k / 1M entities in one table. Threshold ≥ 0.90 / 0.95 / 0.95.
- **`FragmentationBenchmark`**: `move` over 100k / 1M entities spread evenly over 64 tables (six one-`byte` marker
  components). Threshold ≥ 0.90.
- **`PropertyKindsBenchmark`**: `MIXED`, one property of each primitive type, an enum and a `String`, numbers updated
  and references only read; `WIDE`, workload W2 (one property of 16 read); 100k / 1M. Threshold ≥ 0.95.
- **`EntityIdBenchmark`**: `forget` (`Target`, `@EntityId long`, `World`) over 100k / 1M entities in one table, a
  quarter of the targets dead; the baselines read the same entities column and call `isAlive` through the same `World`
  instance. Threshold ≥ 0.95.
- **`GroupOverheadBenchmark`**: 64 `move`-shaped systems (8 hosts × 8) over 100 entities, plus 15 empty matching
  tables left by churn; the baseline calls 64 hand-written loop classes through one abstract method, each walking the
  same 16 tables (15 of them empty), so the ratio includes skipping empty tables. Threshold ≥ 0.90.
- **`WorldChurnBenchmark`**: between ticks, 100k entities; per operation, destroy one entity, create one, two
  `world.add` with one property set through each returned view. One method, `generic`; no ratio (no hand-written
  equivalent): throughput reported.

Engine build and injector creation are setup (§8.6): no throughput criterion; their time for the `ecs-tests` fixture
is reported. The exact zero-allocation criteria are `ZeroAllocationTest` and `BenchmarkAllocationTest` above.
