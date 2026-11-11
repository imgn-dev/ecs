# Milestone 4: System kinds, ordering and phases

## Scope

- **No-entity systems**: a system with no non-optional component parameter and no component-requiring annotation runs
  once per tick of its group, with `@Delta float`, `World`, `Commands`, `Store<C>` and `Query` parameters (vision §3.2
  "System kinds", §7.6).
- **Interval systems**: `@Interval(amount)` on per-entity and no-entity systems, with the clamped accumulator rule:
  `accumulator = min(accumulator + delta, 2 * amount)`, at most one run per tick, `amount` as the delta of that run
  (vision §3.2, [system-kinds](../decisions/system-kinds.md)).
- **Unique system names per class**: two system methods with the same name in one class, overloads included, are a
  compile error (vision §3.2, §7.1).
- **Ordering constraints**: repeatable `@Before`/`@After` with the host form, the precise `method` form and the
  same-class form; targets recorded by binary name; absent targets without effect; processor and engine-build checks;
  retention checks on group, phase and aspect annotations (vision §3.2 "Defined order", §7.9,
  [system-ordering](../decisions/system-ordering.md)).
- **The defined order**: topological sort of the constraint edges picking the lowest (host binary name, declaration
  index) among ready systems, keyless barrier nodes released as soon as ready; cycles are compile errors within one
  compilation and engine-build errors across modules, naming the cycle (vision §7.9,
  [scheduling](../decisions/scheduling.md)).
- **Phases**: `@PhaseAnnotation(group, before, after)`, generated phase descriptors (`$PreUpdate$$Phase`, `@IntoSet`),
  phase entry and exit nodes in the group's graph, empty phases still ordering their neighbours, unordered sibling
  phases imposing nothing (vision §3.2, §4.1, §7.9, [group-phases](../decisions/group-phases.md)).
- **The shipped lifecycle**: `@Update` with `@PreUpdate`/`@PostUpdate`, `@Render` (declared `parallel = false`) with
  `@PreRender`/`@PostRender`, declared exactly like user groups (vision §3.2).
- **`@Flush` as a barrier node** of the group's graph, with an edge from every earlier system and to every later one
  (vision §7.11 "Between systems: the graph").
- **`engine.systems(phase)`** throws `IllegalArgumentException`; `engine.systems(G)` returns the group with all its
  phases (vision §7.1).
- Groups run **sequentially, in the defined order**, on the loop thread (vision §7.11, last paragraph of "Running the
  graph").

## Non-goals

- Conflict edges, transitive reduction, `@Reads`/`@Writes`, execution of the graph on workers, and the meaning of
  `@GroupingAnnotation(parallel)`: Milestone 11. This milestone declares the `parallel` element so the shipped
  `@Render` has its final form; nothing reads it yet.
- `@Standalone`, handles, activation and a system's own tick, including the processor rejecting ordering constraints
  that name a standalone system: Milestone 5.
- Provider-before-consumer edges and the retention check on value annotations: Milestone 6.
- `@Changed`/`@Added` as component-requiring annotations: Milestone 7. Observers: Milestone 8.
- `EngineConfig` filters by group or host, and how they interact with ordering targets: Milestone 13.

## Modules

- `ecs-processor`: a phase step (annotation types marked `@PhaseAnnotation`: checks, descriptor generation); the host
  step learns no-entity and interval systems, ordering constraints, phases, unique names and the retention checks;
  compile-time cycle detection over the systems and phases visible in the compilation.
- `ecs`: annotations `@Interval`, `@Before`, `@After`, `@PhaseAnnotation`, the `parallel` element of
  `@GroupingAnnotation`, the shipped `@Update`, `@PreUpdate`, `@PostUpdate`, `@Render`, `@PreRender`, `@PostRender`;
  `be.imgn.ecs.spi.PhaseDescriptor` and the ordering metadata of `GeneratedSystem`; internal graph builder, order
  algorithm and sequential runner. POM: `ecs-processor` joins `ecs`'s `annotationProcessorPaths` (appended, as in
  [build-overrides](../decisions/build-overrides.md)) so the shipped phases get generated descriptors; this is the
  first milestone that needs it (see Dependencies).
- `ecs-tests`: end-to-end tests for kinds, ordering, phases and cycles across separately compiled sources; compile-error
  tests that need the runtime annotations.
- `ecs-benchmarks`: the benchmarks of the performance criteria below.
- `ecs-testing`: unchanged.

## API sketch

```java
// be.imgn.ecs
@Retention(CLASS) @Target(METHOD)
public @interface Interval { float value(); }                 // seconds of delta; positive and finite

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
public abstract class GeneratedSystem {
    // reported once at engine build, never read on the hot path
    protected GeneratedSystem(SystemInfo info) { ... }
}
public record SystemInfo(String host, String method, int declarationIndex, String group, String phase,
                         boolean flush, float interval, List<OrderingConstraint> constraints) { ... }
public record OrderingConstraint(boolean before, String host, String method) { ... }   // binary names
```

`phase` equals `group` for the main phase; `interval` is `0` for a system without `@Interval`. The records are setup
metadata built from constants of the generated class.

Generated artifacts:

- `$PreUpdate$$Phase extends PhaseDescriptor` (public final, in the phase's package, `@IntoSet(PhaseDescriptor.class)`)
  for every `@PhaseAnnotation` type, including the four shipped ones in `ecs`.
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

A user phase of the shipped group, and the lifecycle in the loop:

```java
@PhaseAnnotation(group = Update.class, after = PostUpdate.class)
@Target(ElementType.METHOD)
public @interface LateUpdate {}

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

## Dependencies

- Milestone 1: generated system classes, contributions, `Engine`/`World` beans, groups, `SystemGroup.tick`, the JMH
  harness with both baselines and the exact zero-allocation test.
- Milestone 2: `Commands` and `Store<C>` (parameters of no-entity systems), `@Flush` and its flush semantics, which
  this milestone places in the graph as a barrier node.
- Milestone 3: aspect annotations (component-requiring annotations for the kind rule, retention check on
  `@AspectAnnotation` types) and `Query` parameters of no-entity systems.
- Running `ecs-processor` on `ecs` itself: Milestone 1 proves that a reactor module resolves on
  `annotationProcessorPaths` (for `ecs-tests` and `ecs-benchmarks`); this milestone is the first to apply it to `ecs`,
  for the shipped phases, verifies it for a full reactor build and for `./mvnw -pl ecs -am verify` from a local
  repository holding no `be.imgn.ecs` artifact, and records the outcome in a decision record; Milestone 9 reuses it for
  `ChildOf`. The fallback, if it is unreliable: if reactor resolution fails, the four phase descriptors are written by
  hand in `ecs` and an `ecs-tests` test compares each to the descriptor ecs-processor generates for the same
  declaration.

## Prerequisites from gaia and inject

Used from the published gaia 0.1.2 and inject 0.1.1, all present in the published jars:

- gaia-processing: `Step.metaAnnotations()` with `AnnotatedElements.withAnnotationsAnnotatedWith` for methods carrying
  group or phase annotations, `annotatedWith` for the `@PhaseAnnotation` types themselves;
  `ProcessingContext.annotations(element, name)`, which looks into repeatable containers (`@Before.List`);
  `AnnotationReader.type`/`types` for class values, including the `void.class` default; reading
  `@Retention` and the group and phase annotations of target classes loaded from class files (`CLASS` retention
  suffices, as `Step.metaAnnotations` documents); `Diagnostics.Report.annotation(...).attribute("method")` to point
  at the offending element; `ClassName.generatedName` for `$PreUpdate$$Phase`.
- inject: `@IntoSet` for phase descriptors.

Missing: none.

## Test requirements

Processor tests (gaia-processing-testing, annotations declared in the test sources), one compile-error test per check:

- `@Interval` value zero, negative, NaN or infinite.
- `@EntityId` on a no-entity system; a system whose only components are `@Nullable` (kept from Milestone 3, now
  reported against the kind rule).
- Two system methods with the same name in one class, including overloads and a method in another phase.
- A method carrying two group or phase annotations (a group and one of its phases included).
- `@Before`/`@After` with neither a class nor a method; a host-level constraint on the declaring class (message
  points to `method = ...`); a host-level constraint whose class has no system in the same group and phase (message
  points to `method = ...` when the class has systems in another phase); a `method` naming no system of the class; a
  `method` naming a system of another group; a system naming itself; each check for targets read from class files
  (a pre-compiled target class on the class path).
- `@Retention(SOURCE)` on a group annotation, a phase annotation and an `@AspectAnnotation` annotation.
- `@PhaseAnnotation` with neither `before` nor `after`; `group` that is not a `@GroupingAnnotation`; a `before` or
  `after` entry naming a phase of another group; a phase cycle (two phases, and a three-phase cycle through the main
  phase).
- Ordering cycles within one compilation: two systems, a cycle through a host-level constraint, and a constraint that
  contradicts phase order; each message names the cycle in order.
- Generated phase descriptors and generated no-entity and interval system classes compile without warnings under
  `-Xlint:all -Werror`; constraints are recorded by binary name (nested classes included), never by class literal.

Runtime unit tests (`ecs`):

- The order algorithm on synthetic graphs: tie-break by host binary name then declaration index; constraints
  overriding declaration order; interleaving of two classes; keyless entry/exit nodes released immediately; an empty
  phase ordering its neighbours; two phases both before the main phase imposing nothing between their systems; the
  `@Flush` barrier edges; cycle messages naming every node of the cycle.
- The interval accumulator: the vision's 0.3 s ticks with a 0.5 s interval run at 0.6, 1.2, 1.5, 2.1 s; exactly
  representable deltas (0.25 s ticks, 0.375 s interval) run at 0.5, 0.75, 1.25, 1.5 s; a 10 s stall runs once, then at
  most once more on the next tick; the delta passed is the amount.

End-to-end tests (`ecs-tests`):

- The vision's `Movement`/`Combat`/`Effects` example yields `aim`, Movement's systems, `collide`, then `explode`,
  observed through a recording service; the result is identical across class-path orders.
- The shipped lifecycle: one `update.tick` runs `@PreUpdate`, `@Update`, `@PostUpdate` and a user `@LateUpdate` in
  order; `render.tick` likewise; a phase with no system still orders the phases around it.
- Separately compiled modules: a constraint naming a host whose module is absent from the path has no effect; a
  cross-module ordering cycle and a cross-module phase cycle fail engine build naming the cycle; a target recompiled
  into another group fails engine build.
- `engine.systems(PreUpdate.class)` throws `IllegalArgumentException`; `@Flush` in `@Update` applies the commands of
  earlier `@PreUpdate` and `@Update` systems before later ones.
- No-entity systems with `World`, `Commands`, `Store<C>` and `Query` parameters run once per tick.

## Acceptance criteria

### Functional

- Every test above passes in `./mvnw verify`; generated code compiles warning-free under the parent's flags.
- The defined order of a group is identical across runs, class-path orders and JVMs, and equals the order the vision's
  examples state.

### Performance

Benchmarks in `ecs-benchmarks`; ratios against the flyweight-structured hand-written baseline, the idiomatic-baseline
ratio reported with JVM, CPU and core count:

- `NoEntitySystemBenchmark`: a group of 64 no-entity systems, each incrementing a host counter, one tick per op.
  Flyweight baseline: an array of 64 hand-written final subclasses of an abstract class called in order. Gate:
  ≥ 0.90 of the baseline; the per-system dispatch cost (ns) is reported.
- `IntervalSystemBenchmark`: a per-entity interval system (`Position`, `@Read Velocity`) over 10k, 100k and 1M
  entities, ticks of half the interval so it fires every second tick. Baseline: the same accumulator around the
  hand-written flyweight loop. Gate: ≥ 0.95 at each size.
- `PhasedGroupBenchmark`: `@PreUpdate`, `@Update` and `@PostUpdate` with 8 per-entity systems each over 100k entities
  (two to four small components per system), 4 no-entity systems, 16 ordering constraints and one `@Flush` with an
  empty buffer. Baseline: the same loops hand-written in the same order. Gate: ≥ 0.95. Milestone 1's per-entity
  iteration benchmark keeps its own gate when its system sits in a phase with constraints.
- `OrderBenchmark` (setup, single-shot): computing the defined order of synthetic graphs of 1,000 and 10,000 systems
  with 6 phases and two constraints per system. Gate: under 10 ms for 10,000 systems after warm-up; not on the hot
  path, so allocation is reported only.
- `gc.alloc.rate.norm` < 0.01 B/op for every tick benchmark in steady state.
- The exact zero-allocation test in `ecs-tests` is extended: over N ticks of a group with three phases, no-entity and
  interval systems (firing and not), ordering constraints and a `@Flush` barrier, the loop thread allocates zero
  bytes.
