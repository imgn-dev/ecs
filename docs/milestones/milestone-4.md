# Milestone 4: System kinds, ordering and phases

## Scope

- **No-entity systems**: a system with no non-optional component parameter and no component-requiring annotation runs
  once per tick of its group, with `@Delta float`, `World`, `Commands`, `Store<C>` and `Query` parameters (vision §3.2
  "System kinds", §7.6). Component-requiring means an aspect with a requirement (combined `all` or `any` non-empty,
  as Milestone 3 defines it). Milestone 3's "no component parameter and no requirement" error narrows to its one
  remaining case: a system whose aspect has exclusions only (`@Without`, an aspect annotation with only `without`)
  is a compile error, since an exclusion filters entities and a no-entity system has none. The engine registers no
  tables for a no-entity system, recognized from its `SystemInfo` (no components, empty `all` and `any`), which
  Milestone 3's matching would otherwise give every table.
- **Interval systems**: `@Interval(amount)` on per-entity and no-entity systems, with the clamped accumulator rule:
  `accumulator = min(accumulator + delta, 2 * amount)`, at most one run per tick, `amount` as the delta of that run
  (vision §3.2, [system-kinds](../decisions/system-kinds.md)).
- **Unique system names per class**: two system methods with the same name in one class, overloads included, are a
  compile error (vision §3.2, §7.1).
- **Ordering constraints**: repeatable `@Before`/`@After` with the host form, the precise `method` form and the
  same-class form; targets recorded by binary name; absent targets without effect; the processor checks listed under
  Test requirements and the engine-build checks below; retention checks on group, phase and aspect annotations
  (vision §3.2 "Defined order", §7.9, [system-ordering](../decisions/system-ordering.md)).
- **The defined order**: topological sort of the constraint edges (explicit and phase) picking the lowest (host binary
  name, declaration index) among ready systems; cycles are compile errors within one compilation and engine-build
  errors across modules, naming the cycle (vision §7.9, [scheduling](../decisions/scheduling.md)). Every system,
  `@Flush` systems included, is sorted by its own key; only phase entry and exit nodes carry no key, and they are
  released as soon as they are ready.
- **Phases**: `@PhaseAnnotation(group, before, after)`, generated phase descriptors (`$PreUpdate$$Phase`, `@IntoSet`),
  phase entry and exit nodes in the group's graph, empty phases still ordering their neighbours, unordered sibling
  phases imposing nothing (vision §3.2, §4.1, §7.9, [group-phases](../decisions/group-phases.md)).
- **The shipped lifecycle**: `@Update` with `@PreUpdate`/`@PostUpdate`, `@Render` (declared `parallel = false`) with
  `@PreRender`/`@PostRender`, declared exactly like user groups (vision §3.2).
- **`@Flush` as a barrier node** of the group's graph (vision §7.11 "Between systems: the graph"). Its edges, from
  every earlier system and to every later one, are derived from the defined order once it is computed; they never
  change it. An unconstrained `@Flush` system keeps its tie-break position. The flush point belongs to the schedule,
  not to the system's run: it is applied whether or not the system runs that tick (an interval system that does not
  fire; from Milestone 5, an inactive one).
- **`engine.systems(phase)`** throws `IllegalArgumentException`; `engine.systems(G)` returns the group with all its
  phases (vision §7.1).
- Groups run **sequentially, in the defined order**, on the loop thread (vision §7.11, last paragraph of "Running the
  graph"). The runner iterates a flat `GeneratedSystem[]` in the defined order, with the flush points as precomputed
  indices; entry, exit and barrier nodes exist only at engine build, and no graph is traversed per tick.

**Engine-build checks** (vision §4.2 step 1, §7.9 "Engine build checks again"). A host is present when the engine has
its contribution. Each failure names both systems, or the system and the phase:

| Case | Outcome |
|---|---|
| Target host absent (module missing, host excluded by a condition or, from Milestone 13, by an `EngineConfig` filter) | no effect |
| Present host; the `method` names no system of it | error |
| Present host; the precise target is in another group | error |
| Present host; a host-level target has no system in the constraining system's group and phase | error |
| A system whose phase has no descriptor (phase compiled without `ecs-processor`) | error naming the phase |
| A system whose recorded group differs from its phase descriptor's group (phase recompiled) | error |
| A phase `before`/`after` entry naming another group's phase, or a known group key other than its own | error |
| A phase `before`/`after` entry naming no known phase or group | no effect (absent) |
| Two descriptors for one phase (a hand-written fallback beside a generated one) | error naming the phase |
| A cycle across modules (systems, phases, or both) | error naming the cycle |

Groups have no descriptors: a group key is known when a present `SystemInfo` or `PhaseDescriptor` records it as its
`group`; a phase is known when its descriptor is present.

## Non-goals

- Conflict edges, transitive reduction, `@Reads`/`@Writes`, execution of the graph on workers, and the meaning of
  `@GroupingAnnotation(parallel)`: Milestone 11. This milestone declares the `parallel` element so the shipped
  `@Render` has its final form; nothing reads it yet.
- `@Standalone`, handles, activation and a system's own tick, including the checks rejecting ordering constraints that
  name a standalone system: Milestone 5.
- Provider-before-consumer edges and the retention check on value annotations: Milestone 6.
- `@Changed`/`@Added` as component-requiring annotations: Milestone 7. Observers: Milestone 8.
- `EngineConfig` filters by group or host, and how they interact with ordering targets: Milestone 13.

## Modules

- `ecs-processor`: a phase step (annotation types marked `@PhaseAnnotation`: checks, descriptor generation); a
  retention step over the types marked `@GroupingAnnotation`, `@PhaseAnnotation` and `@AspectAnnotation`, used or not;
  the host step learns no-entity and interval systems, ordering constraints, phases, unique names; steps on
  `@Interval`, `@Before`, `@After` (containers included) rejecting them on methods that are not systems; compile-time
  cycle detection over the systems and phases visible in the compilation.
- `ecs`: annotations `@Interval`, `@Before`, `@After`, `@PhaseAnnotation`, the `parallel` element of
  `@GroupingAnnotation`, the shipped `@Update`, `@PreUpdate`, `@PostUpdate`, `@Render`, `@PreRender`, `@PostRender`;
  `be.imgn.ecs.spi.PhaseDescriptor` and the ordering metadata of `SystemInfo`; `Engine` gains a `Set<PhaseDescriptor>`
  dependency (no `@Default` provider: `ecs` always contributes its four phases); internal graph builder, order
  algorithm, engine-build checks and sequential runner. POM: `ecs-processor` joins `ecs`'s `annotationProcessorPaths`
  (appended, as in [build-overrides](../decisions/build-overrides.md)) so the shipped phases get generated
  descriptors; this is the first milestone that needs it (see Dependencies).
- `ecs-tests`: end-to-end tests for kinds, intervals, ordering, phases and engine-build checks across separately
  compiled sources; compile-error tests that need the runtime annotations.
- `ecs-benchmarks`: the benchmarks of the performance criteria below.
- `ecs-testing`: unchanged.

## API sketch

```java
// be.imgn.ecs
@Retention(CLASS) @Target(METHOD)
public @interface Interval { float value(); }                 // in units of the tick delta; positive and finite

@Retention(CLASS) @Target(METHOD) @Repeatable(Before.List.class)
public @interface Before {
    Class<?> value() default void.class;                      // void.class: the declaring class
    String method() default "";                               // "": every system of the host in this group and phase
    @Retention(CLASS) @Target(METHOD) @interface List { Before[] value(); }
}
// @After: same shape, @Repeatable(After.List.class)

@Retention(CLASS) @Target(ANNOTATION_TYPE)
public @interface PhaseAnnotation {
    Class<? extends Annotation> group();
    Class<? extends Annotation>[] before() default {};       // the group itself or phases of it
    Class<? extends Annotation>[] after() default {};        // at least one entry over both
}

public @interface GroupingAnnotation { boolean parallel() default true; }   // element added; read in Milestone 11

@GroupingAnnotation @Target(METHOD) public @interface Update {}
@PhaseAnnotation(group = Update.class, before = Update.class) @Target(METHOD) public @interface PreUpdate {}
@PhaseAnnotation(group = Update.class, after = Update.class) @Target(METHOD) public @interface PostUpdate {}
@GroupingAnnotation(parallel = false) @Target(METHOD) public @interface Render {}
// @PreRender and @PostRender likewise

public interface Engine {
    SystemGroup systems(Class<? extends Annotation> group);   // now throws IllegalArgumentException for a phase
}

// be.imgn.ecs.spi (for generated code only)
public abstract class PhaseDescriptor {
    protected PhaseDescriptor(String phase, String group, List<String> before, List<String> after) { ... }
}
public final class SystemInfo {   // Milestone 1's immutable class, Milestone 2's flush flag, Milestone 3's withAspect;
                                  // each with... method returns a copy, so no constructor outgrows Checkstyle's
                                  // 7-parameter limit; the contribution chains them after the constructor:
    public SystemInfo withPhase(String phase);              // default: the group
    public SystemInfo withInterval(float interval);         // default: 0, no interval
    public SystemInfo withConstraints(OrderingConstraint... constraints);   // default: none
    public String phase();
    public float interval();
    public List<OrderingConstraint> constraints();
}
public record OrderingConstraint(boolean before, String host, String method) { ... }   // binary names
```

`phase` equals `group` for the main phase; `interval` is `0` for a system without `@Interval`. An
`OrderingConstraint`'s `method` is `""` for a host-level constraint. All are setup metadata, written inline by the
generated contribution as Milestone 3's aspect is, read once at engine build, never on the hot path; the interval's
amount is also a constant of the generated system class, which runs the accumulator.

Generated artifacts:

- `$PreUpdate$$Phase extends PhaseDescriptor` (public final, in the phase's package, `@IntoSet(PhaseDescriptor.class)`,
  a public no-argument `@Inject` constructor passing constants) for every `@PhaseAnnotation` type, including the four
  shipped ones in `ecs`.
- System classes of no-entity systems: `run(float delta)` calls the host method once, parameters passed straight
  through. Interval systems keep a `double` accumulator field and run the accumulator check before the loop or call:

```java
// Generated for Movement.autosave(@Delta float) with @Interval(0.5f) — simplified.
@Override
public void run(float delta) {
    accumulator = Math.min(accumulator + delta, 2.0 * 0.5f);
    if (accumulator < 0.5f) { return; }
    accumulator -= 0.5f;
    host.autosave(0.5f);
}
```

### As built

Where the code differs from the sketch above ([plan](../plans/milestone-4.md), its decisions and amendments):

- `SystemInfo` takes ordering metadata through copies, `withPhase(String)`, `withInterval(float)` and
  `withConstraints(OrderingConstraint...)`, chained after `withAspect` only when not default; constraints list every
  `@Before`, then every `@After`.
- The generated phase descriptors' inject factories have escaped names (`be.imgn.ecs.$$0PreUpdate$0$0Phase$$Factory`
  and the three others), listed in `ecs`'s `provides`; `ecs` declares `requires transitive be.imgn.inject`
  ([processor-on-ecs](../decisions/processor-on-ecs.md)).
- Engine-build messages: `Ordering cycle in group G: a.A#x -> … -> a.A#x`; `P is a phase of group G: tick the group,
  which runs every phase of it`; a group key recompiled into a phase fails too. Compile-time cycle messages use the
  same `" -> "` arrows and name systems `binary.Host.method`.
- Misplaced `@Interval`, `@Flush`, `@Before` and `@After` are reported on the annotation.
- `IterationBenchmark`'s `phased` variant runs its own groups and phases (`AccessorUpdate`, `FieldUpdate` with pre and
  post phases), since every benchmark engine shares the module's contributions; the end-to-end example lives in
  `be.imgn.ecs.tests.ordering`, and its `Movement.countFrames` records itself instead of a `frames` field never read.

## Usage examples

No-entity and interval systems, from the vision's `Movement`:

```java
public final class Movement {
    private int frames;

    @Update
    void countFrames() { frames++; }                 // once per update tick

    @Update
    @Interval(0.5f)
    void autosave(@Delta float delta) { ... }        // delta is 0.5f whenever it runs
}
```

Ordering, all three forms, with the vision's `Combat` (`aim` runs before Movement's systems by the tie-break, `collide`
after them):

```java
@Component public class Targeting { public float range; public float cooldown; }

public final class Combat {
    @Update
    @After(Movement.class)                              // every @Update system of Movement
    @Before(value = Effects.class, method = "explode")  // that precise system, in any phase of Update
    void collide(@Read Position position, @Read Hitbox hitbox, @EntityId long entity) { ... }

    @Update
    @Before(method = "collide")                         // a system of this class
    void aim(Targeting targeting, @Read Position position) { ... }
}
```

A flush point placed by the tie-break and a constraint: `spawn` sorts by its own key, and everything recorded before
it in the tick applies right after it:

```java
public final class Spawning {
    @Update
    @Flush
    @After(Combat.class)       // after Combat's systems, so Movement's too; Effects.explode precedes it by key
    void spawn(Commands commands, @Read Store<Portal> portals) { ... }
}
```

A user phase of the shipped group, and the lifecycle in the loop:

```java
@PhaseAnnotation(group = Update.class, after = PostUpdate.class)
@Target(ElementType.METHOD)
public @interface LateUpdate {}

@Component public class Follower { public float x, y; public float lag; }   // eased towards Position

public final class Followers {
    @LateUpdate
    void follow(Follower follower, @Read Position position) { ... }   // after every @PostUpdate system
}

var update = engine.systems(Update.class);    // PreUpdate, Update, PostUpdate, LateUpdate
var render = engine.systems(Render.class);
engine.systems(PreUpdate.class);              // IllegalArgumentException: a phase is part of its group's tick
while (running) {
    update.tick(updateDelta);
    render.tick(renderDelta);
}
```

Compile errors, reported on the offending element:

```java
@PhaseAnnotation(group = Update.class, after = Render.class)   // Render is another group, not a phase of Update
@Retention(RetentionPolicy.SOURCE)                             // and SOURCE retention hides it from other modules
@Target(ElementType.METHOD)
public @interface MisplacedPhase {}

public final class Mistakes {
    @Update void tick() {}
    @PostUpdate void tick(@Delta float delta) {}       // a second system named tick in this class
    @PostUpdate @After(Movement.class) void b() {}     // Movement has no @PostUpdate system: use method = ...
    @Update @Before(method = "c") void c() {}          // a system naming itself
    @Interval(1f) void d() {}                          // @Interval on a method that is not a system
    @Update @Without(Frozen.class) void e() {}         // an exclusion without a component requirement
}
```

## Dependencies

- Milestone 1: generated system classes, contributions, `Engine`/`World` beans, groups, `SystemGroup.tick`, the JMH
  harness with both baselines and the exact zero-allocation test.
- Milestone 2: `Commands` and `Store<C>` (parameters of no-entity systems), `@Flush` and its flush semantics, which
  this milestone places in the graph as a barrier node.
- Milestone 3: aspect annotations (component-requiring annotations for the kind rule, retention check on
  `@AspectAnnotation` types) and `Query` parameters of no-entity systems.
- Running `ecs-processor` on `ecs` itself is owned by this milestone: Milestone 1 proves that a reactor module resolves
  on `annotationProcessorPaths` (for `ecs-tests` and `ecs-benchmarks`); this milestone applies it to `ecs` for the
  shipped phases, verifies it (see the functional criteria) and records the outcome in a decision record, which also
  covers `ChildOf`, compiled the same way in Milestone 9. The fallback, if reactor resolution is unreliable: the four
  phase descriptors are written by hand in `ecs` with exactly the generated names and shapes
  (`be.imgn.ecs.$PreUpdate$$Phase` and so on), since user modules' processor requires a `$X$$Phase` beside each phase
  annotation, and an `ecs-tests` test compares each, class name included, to the descriptor ecs-processor generates
  for the same declaration.

## Prerequisites from gaia and inject

Used from the published gaia 0.2.0 and inject 0.2.0, all present in the published jars:

- gaia-processing: `Step.metaAnnotations()` with `AnnotatedElements.withAnnotationsAnnotatedWith` for methods carrying
  group or phase annotations; `Step.annotations()` with `AnnotatedElements.annotatedWith` for the types marked
  `@PhaseAnnotation`, `@GroupingAnnotation` and `@AspectAnnotation` (retention checks on unused ones too), and for
  methods carrying `@Interval`, `@Before` or `@After` (repeatable containers count, as `Step` documents);
  `ProcessingContext.annotations(element, name)`, which looks into repeatable containers (`@Before.List`);
  `AnnotationReader.type`/`types` for class values, including the `void.class` default; reading `@Retention` and the
  group and phase annotations of target classes loaded from class files (`CLASS` retention suffices, as
  `Step.metaAnnotations` documents); `Diagnostics.Report.annotation(...).attribute("method")` to point at the
  offending element; `ClassName.generatedName` for `$PreUpdate$$Phase`. Binary names of targets come from
  `Elements.getBinaryName` (`ProcessingContext.elements()`).
- inject: `@IntoSet` for phase descriptors.

Missing: none.

## Test requirements

Processor tests (gaia-processing-testing, annotations declared in the test sources), one compile-error test per check:

- `@Interval` value zero, negative, NaN or infinite.
- `@Interval`, `@Before`, `@After`, `@Before.List` and `@After.List` on a method that is not a system.
- `@EntityId` on a no-entity system; a system whose only components are `@Nullable` (kept from Milestone 3, now
  reported against the kind rule); a system whose only aspect requirements are exclusions (`@Without`, and an aspect
  annotation with only `without`).
- Two system methods with the same name in one class, including overloads and a method in another phase.
- A method carrying two group or phase annotations (a group and one of its phases included).
- `@Before`/`@After` with neither a class nor a method; a host-level constraint on the declaring class (message
  points to `method = ...`); a host-level constraint whose class has no system in the same group and phase (message
  points to `method = ...` when the class has systems in another phase); a `method` naming no system of the class; a
  `method` naming a system of another group; a system naming itself; each check for targets read from class files
  (a pre-compiled target class on the class path).
- `@Retention(SOURCE)` on a group annotation, a phase annotation and an `@AspectAnnotation` annotation, each both used
  by a system and unused in its compilation.
- `@PhaseAnnotation` with neither `before` nor `after`; `group` that is not a `@GroupingAnnotation`; a `before` or
  `after` entry naming a phase of another group, another group's annotation, or an annotation that is neither a group
  nor a phase; an annotation type marked both `@GroupingAnnotation` and `@PhaseAnnotation`; a phase cycle (two phases,
  and a three-phase cycle through the main phase).
- A system using a phase annotation read from a class file that has no generated `$X$$Phase` beside it.
- Ordering cycles within one compilation: two systems, a cycle through a host-level constraint, and a constraint that
  contradicts phase order; each message names the cycle in order.
- Generated phase descriptors and generated no-entity and interval system classes compile without warnings under
  `-Xlint:all -Werror`; constraints are recorded by binary name (nested classes included), never by class literal.

Runtime unit tests (`ecs`):

- The order algorithm on synthetic graphs: tie-break by host binary name then declaration index; constraints
  overriding declaration order; interleaving of two classes; keyless entry/exit nodes released immediately; an empty
  phase ordering its neighbours; two phases both before the main phase imposing nothing between their systems; an
  unconstrained `@Flush` system keeping its tie-break position, with barrier edges derived from the order; cycle
  messages naming every node of the cycle.
- Each engine-build check of the Scope table on synthetic descriptors and metadata, with its message.
- The runner's flat array and flush indices match the computed order.
- A no-entity system gets no tables: its `tables` array stays empty when tables are created before and after engine
  build.

End-to-end tests (`ecs-tests`):

- The vision's `Movement`/`Combat`/`Effects` example, with `Effects` declaring one system, `explode` in `@Update`,
  yields `aim`, Movement's systems, `collide`, then `explode`, observed through a recording service; the result is
  identical across class-path orders.
- Interval systems, generated, one no-entity and one per-entity, each recording its runs and the delta it received:
  the vision's 0.3 ticks with a 0.5 interval run at 0.6, 1.2, 1.5, 2.1; exactly representable deltas (0.25 ticks,
  0.375 interval) run at 0.5, 0.75, 1.25, 1.5; a single tick of 10 runs once, the next 0.3 tick once more, and the
  0.3 cadence then resumes; the delta passed is always the amount.
- The shipped lifecycle: one `update.tick` runs `@PreUpdate`, `@Update`, `@PostUpdate` and a user `@LateUpdate` in
  order; `render.tick` likewise; a phase with no system still orders the phases around it.
- Separately compiled modules, one test per row of the engine-build table: a constraint naming a host whose module is
  absent has no effect; a `method` target renamed in a recompiled module; a target recompiled into another group; a
  host-level target recompiled with no system left in the phase; a phase compiled without `ecs-processor`; a phase
  recompiled into another group; a phase entry recompiled to name another group's phase, and one recompiled to name
  another group's key, which fails while a system or phase of that group is present and has no effect otherwise; a phase
  entry naming a phase whose module is absent (no effect); a hand-written descriptor beside the generated one; a
  cross-module ordering cycle and a cross-module phase cycle, each failing engine build with the message of the table.
- `engine.systems(PreUpdate.class)` throws `IllegalArgumentException`; `@Flush` in `@Update` applies the commands of
  earlier `@PreUpdate` and `@Update` systems before later ones; an interval `@Flush` system on a tick where it does
  not fire still applies the commands recorded before it.
- No-entity systems with `World`, `Commands`, `Store<C>` and `Query` parameters run once per tick; an immediate
  structural store call (`add(entity, value)`, `add(entity)`, `remove(entity)`) from one throws
  `IllegalStateException`.

## Acceptance criteria

### Functional

- Every test above passes in `./mvnw verify`; generated code compiles warning-free under the parent's flags.
- The build order: a full reactor build, and `./mvnw -pl ecs -am verify` from a local repository holding no
  `be.imgn.ecs` artifact, both pass with `ecs-processor` generating the shipped phase descriptors in `ecs`, or the
  fallback above is in place with its comparison test; the outcome is recorded in a decision record.
- The defined order of a group is identical across runs and class-path orders, as tested, and equals the order the
  vision's examples state. It is independent of the JVM by construction: its key uses only binary names and
  declaration indices, never hash codes or identity order.
- The documentation says there is no `@System` annotation, and why: it would shadow `java.lang.System`. It lists
  every way to declare a system: a group annotation, or a phase annotation. The package documentation says this
  with an example of each. The docs of `@GroupingAnnotation`, `@PhaseAnnotation`, `Engine` and `SystemGroup` repeat
  it and link to the package documentation. The guide does too (Milestone 14).

### Performance

Harness rules and method names of Milestone 1 (vision §8.5): a single-shape benchmark has `accessor` /
`accessorBaseline` and `field` / `fieldBaseline`, its threshold applies to each shape, and `accessor` / `field` is
reported; a mixed-shape one has `library` / `shapeBaseline`; both report the ratios to `idiomaticBaseline`. A
benchmark whose systems touch no component has no shape: it uses the accessor names alone, as Milestone 3's
`QueryLookupBenchmark` does.

- **`NoEntitySystemBenchmark`** (no shape): a group of 64 no-entity systems, each incrementing a host counter, one tick
  per op. `accessorBaseline`: an array of 64 hand-written final subclasses of an abstract class called in order.
  `idiomaticBaseline`: one hand-written method calling the 64 host methods directly. Threshold ≥ 0.90; the per-system
  dispatch cost (ns) is reported.
- **`IntervalSystemBenchmark`** (single-shape, both shapes: `Position` and `Velocity` of one shape): a per-entity
  interval system (`Position`, `@Read Velocity`) over 10k, 100k and 1M entities, ticks of half the interval so it
  fires every second tick. `accessorBaseline` and `fieldBaseline`: the same accumulator around the hand-written loop
  of that shape; `idiomaticBaseline`: around the direct-index loop. Threshold ≥ 0.95 at each size.
- **`PhasedGroupBenchmark`** (mixed-shape: the systems' components alternate between the two shapes): `@PreUpdate`,
  `@Update` and `@PostUpdate` with 8 per-entity systems each over 100k entities (two to four small components per
  system), 4 no-entity systems, 16 ordering constraints and one `@Flush` with an empty buffer. `shapeBaseline`: the
  same loops hand-written in the same order, each over its components' shape; `idiomaticBaseline`: direct-index.
  Threshold ≥ 0.95.
- **`IterationBenchmark`** (Milestone 1) gains a `@Param phased` (`false`, `true`): `true` places `move` in `@Update`
  beside one `@PreUpdate` and one `@PostUpdate` system and two constraints, ticking the whole group; for `true`, every
  baseline runs the same three loops in the same order. Milestone 1's thresholds (≥ 0.90 / 0.95 / 0.95 at 10k / 100k
  / 1M) hold for both values and both shapes.
- **`OrderBenchmark`** (setup, single-shot): computing the defined order of synthetic graphs of 1,000 and 10,000
  systems with 6 phases and two constraints per system. Threshold: under 10 ms for 10,000 systems after warm-up; not
  on the hot path, so allocation is reported only.

Every tick benchmark's workload allocates exactly 0 bytes over N ticks after warm-up, counted per thread as Milestone
1's harness does ([benchmark-criteria](../decisions/benchmark-criteria.md)); JMH's `-prof gc` is not a criterion. The
exact zero-allocation test in `ecs-tests` is extended: over N ticks of a group with three phases, no-entity and
interval systems (firing and not), ordering constraints and a `@Flush` barrier, the loop thread allocates exactly 0
bytes.
