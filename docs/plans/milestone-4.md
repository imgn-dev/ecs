# Plan: Milestone 4

Implements [Milestone 4](../milestones/milestone-4.md) (system kinds, ordering and phases) on the Milestone 3 code.
The milestone document is the specification; this plan settles how, and the details the milestone leaves open. The
owner approved Milestone 3 on 2026-12-07 and asked to run the remaining milestones without gates.

## Order of work

Four branches off `ecs-design`, each a worktree under `.claude/worktrees/`, squashed and merged back in this order:

1. `m4-processor` (step 2) and `m4-runtime` (step 1), started in parallel: they touch different modules, and the
   processor names runtime types by name only, so it builds against the contract below before the runtime exists.
   `m4-processor` merges first; it also updates `ecs-tests`' `AspectDiagnosticsTest`, whose Milestone 3 messages the
   kind rule rewords. `Engine` takes a `Set<PhaseDescriptor>` with no `@Default`, so an engine cannot be built until
   the shipped descriptors are generated and provided: before its final verify, `m4-runtime` merges `m4-processor`
   (once merged on `ecs-design`) into itself and adds the four descriptor factories to `ecs`'s `module-info.java`
   `provides` list, so it merges green with no in-between state. Until then its unit tests may pass hand-written test
   descriptors (named apart from the generated `$X$$Phase`) to the engines they build.
2. `m4-e2e` (step 3), after both: end-to-end tests and `ZeroAllocationTest`.
3. `m4-bench` (step 4), after both, in parallel with step 3: the benchmarks and their allocation tests.
4. Step 5 (records) on `ecs-design`.

`./mvnw clean verify` passes on each branch before it merges, and on `ecs-design` after each merge.

### Plan check amendments

The [plan check](../reviews/milestone-4-plan-check.md) found no blocker; these points override the steps below:

- The runner keeps its flush points as precomputed indices (an `int[]` of positions in the flat system array), as the
  milestone states, not Milestone 2's `boolean[]` flags; the unit test checks those indices.
- The `processingOver` cycle search reports only cycles that contain at least one system; cycles made only of phase
  nodes are `PhaseStep`'s, so no cycle is reported twice. A cycle is reported on the first system of the cycle, by
  (host binary name, declaration index), that is in the current compilation; the message names the whole cycle.
- Step 3's separately compiled tests cover each case of the milestone, not one per row: besides the table's rows, a
  phase entry recompiled to name another group's phase; one recompiled to name another group's key, failing while a
  system or phase of that group is present and having no effect otherwise; a phase entry naming a phase whose module
  is absent; a cross-module ordering cycle; and a separate cross-module phase cycle.
- The class-path-order test compiles the ordering hosts into separate directories, so reversing the class path
  reverses the contribution order.

## Contract between generated code and the runtime

Steps 1 and 2 run in parallel, so they share these signatures exactly. Everything else is the owning step's choice.

```java
// be.imgn.ecs
@Retention(CLASS) @Target(METHOD) public @interface Interval { float value(); }
@Retention(CLASS) @Target(METHOD) @Repeatable(Before.List.class) public @interface Before {
    Class<?> value() default void.class;
    String method() default "";
    @Retention(CLASS) @Target(METHOD) @interface List { Before[] value(); }
}
// After: the same shape, @Repeatable(After.List.class)
@Retention(CLASS) @Target(ANNOTATION_TYPE) public @interface PhaseAnnotation {
    Class<? extends Annotation> group();
    Class<? extends Annotation>[] before() default {};
    Class<? extends Annotation>[] after() default {};
}
@Retention(CLASS) @Target(ANNOTATION_TYPE) public @interface GroupingAnnotation { boolean parallel() default true; }
@GroupingAnnotation @Retention(CLASS) @Target(METHOD) public @interface Update {}
@PhaseAnnotation(group = Update.class, before = Update.class) @Retention(CLASS) @Target(METHOD)
public @interface PreUpdate {}
@PhaseAnnotation(group = Update.class, after = Update.class) @Retention(CLASS) @Target(METHOD)
public @interface PostUpdate {}
@GroupingAnnotation(parallel = false) @Retention(CLASS) @Target(METHOD) public @interface Render {}
// PreRender, PostRender: as PreUpdate, PostUpdate, with group = Render.class

// be.imgn.ecs.spi
public abstract class PhaseDescriptor {
    protected PhaseDescriptor(String phase, String group, List<String> before, List<String> after);  // copies;
                                              // NPE on null; IAE if before and after are both empty
    public final String phase(); public final String group();
    public final List<String> before(); public final List<String> after();   // binary names, unmodifiable
}
public record OrderingConstraint(boolean before, String host, String method) {}   // NPE on null; method "" =
                                              // every system of host in the constrained system's group and phase
public final class SystemInfo {
    // added, each returning a copy; defaults: phase = group, interval = 0, no constraint
    public SystemInfo withPhase(String phase);
    public SystemInfo withInterval(float interval);   // IAE unless positive and finite
    public SystemInfo withConstraints(OrderingConstraint... constraints);
    public String phase(); public float interval(); public List<OrderingConstraint> constraints();
}
```

Binary names everywhere (`Elements.getBinaryName`), never class literals: a nested target is `a.B$C`.

Generated phase descriptor, for every annotation type marked `@PhaseAnnotation`, in the phase's package:

```java
@IntoSet(PhaseDescriptor.class)
public final class $PreUpdate$$Phase extends PhaseDescriptor {
    @Inject
    public $PreUpdate$$Phase() {
        super("be.imgn.ecs.PreUpdate", "be.imgn.ecs.Update", List.of("be.imgn.ecs.Update"), List.of());
    }
}
```

The contribution chains the copies after the constructor (and after Milestone 3's `withAspect`), each only when it
differs from the default, in this order: `withAspect`, `withPhase`, `withInterval`, `withConstraints`:

```java
var info0 = new SystemInfo("game.Combat", "collide", 0, "be.imgn.ecs.Update", "game.Position", "game.Hitbox")
        .withConstraints(new OrderingConstraint(false, "game.Movement", ""),
                new OrderingConstraint(true, "game.Effects", "explode"));
```

The interval amount is written with `Float.toString(value) + "f"`, which reads back to the same `float`.

Generated no-entity system (no component parameter; any of `@Delta float`, `World`, `Commands`, `Store<C>`,
`Query` parameters, with Milestone 3's `Queries.begin`/`end` around the call when a `Query` parameter exists):

```java
@Override
public void run(float delta) {
    host.countFrames();
}
```

Generated interval system, per-entity or no-entity: a `private double accumulator` field and this prelude; the loop
or call that follows is the system's usual one, reading the local `delta`, which is the amount:

```java
@Override
public void run(float tickDelta) {
    accumulator = Math.min(accumulator + tickDelta, 2.0 * 0.5f);
    if (accumulator < 0.5f) {
        return;
    }
    accumulator -= 0.5f;
    float delta = 0.5f;
    ...   // the loop or the call, unchanged
}
```

The engine recognizes a no-entity system by its `SystemInfo`: `components()`, `all()` and `any()` empty. It
registers no tables for it.

## Step 1: runtime (`ecs`)

### Public API (`be.imgn.ecs`)

- **`Interval`, `Before`, `After`, `PhaseAnnotation`**, the `parallel` element of **`GroupingAnnotation`**, and the
  shipped **`Update`, `PreUpdate`, `PostUpdate`, `Render`, `PreRender`, `PostRender`**: as in the contract,
  documented as the milestone states (the meaning of `parallel` is Milestone 11's; its doc says it is read from
  then).
- **`Engine.systems(Class)`**: IAE when the class is a phase (a present `PhaseDescriptor` names it). The group it
  returns runs every phase of the group, in the defined order.
- **Documentation**: the package documentation says there is no `@System` annotation and why, and lists the two ways
  to declare a system (a group annotation, a phase annotation) with an example of each; the docs of
  `GroupingAnnotation`, `PhaseAnnotation`, `Engine` and `SystemGroup` repeat it and link there. `GroupingAnnotation`'s
  sentence on the order is replaced by the defined order (constraints, phases, then the tie-break).

### SPI (`be.imgn.ecs.spi`)

- **`PhaseDescriptor`**, **`OrderingConstraint`**, **`SystemInfo`**'s additions: as in the contract. `SystemInfo`
  keeps every constructor of Milestones 1–3 and groups its fields so that its private copy constructor stays within
  Checkstyle's 7-parameter limit (for example the aspect lists in one private record, the schedule fields in
  another).

### Internal (`be.imgn.ecs.internal`)

- **`Schedule`** (the graph builder and the order algorithm), built once per engine from every `SystemInfo` and
  `PhaseDescriptor`:
  - Nodes: one per system, keyed (host binary name, declaration index); per phase of a group, the main phase
    (keyed by the group's name) included, a keyless entry node and a keyless exit node, with entry → exit.
  - Edges: entry(P) → system → exit(P) for each system of phase P; for `P.before` naming Q, exit(P) → entry(Q); for
    `P.after` naming Q, exit(Q) → entry(P) (Q is a phase of the same group or the group itself, which stands for its
    main phase); a precise constraint `s before t` gives s → t, `after` gives t → s; a host-level constraint gives
    one edge per system of the host in s's group and phase.
  - Order: Kahn's algorithm per group; ready keyless nodes are released first (a stack), then the ready system with
    the lowest key (a priority queue on the key). O((V + E) log V); no hash or identity order anywhere.
  - Cycles: nodes left unreleased contain a cycle; a depth-first search over them finds one, reported in order
    (`a.B#m -> c.D#n -> a.B#m`, phase nodes as `entry of a.Phase` / `exit of a.Phase`) as an ISE.
  - Barrier edges of each `@Flush` system (from every earlier system, to every later one) are derived from the order
    and exposed for tests and Milestone 11; they never change the order.
  - Output per group: the systems in order (`GeneratedSystem[]`), the flush flags in the same order.
- **Engine-build checks**: every row of the milestone's table, with its message naming both systems or the system and
  the phase. A host is present when a `SystemInfo` names it as `host`; a group key is known when a `SystemInfo` or a
  `PhaseDescriptor` names it as `group`; a phase is known when its descriptor is present. Two descriptors with the
  same `phase()` fail before anything else.
- **`EngineImpl`**: takes `Set<PhaseDescriptor>` (inject wiring, no `@Default`: `ecs` contributes its four), runs
  the checks and `Schedule`, and builds one `SystemGroupImpl` per group from the ordered arrays. No-entity systems get
  no `AspectMasks` and are skipped by the table listener. `systems(phase)` throws IAE naming the phase and its group.
- **`SystemGroupImpl`**: unchanged in shape: a flat array in the defined order, the flush flags as before. A flush
  point is applied whether or not the system did anything, since the interval check is inside the system's `run`.

### POM

`ecs` appends `ecs-processor` to the processor path of its `default-compile` execution only (so its test sources,
whose hand-written components and stores the processor would generate again, compile as before), with a test-scope
dependency on `ecs-processor` for the reactor order, as `ecs-tests` and `ecs-benchmarks` have. Verified on a scratch
copy before this plan: `./mvnw -pl ecs -am verify` from a local repository without `be.imgn.ecs` resolves
`ecs-processor` from the reactor on `ecs`'s main compilation (decision 1). `module-info.java` adds the factories
inject-processor generates for the four descriptors to its `provides be.imgn.inject.context.Factory` list, with the
names inject-processor's compile-time note gives, as it lists the runtime's other beans. They are added when both
branches have merged, before step 3 starts (until then there is nothing to list).

### Unit tests

The milestone's runtime unit tests, in `ecs/src/test`: `Schedule` on synthetic `SystemInfo`s and descriptors (every
order case and every engine-build row with its message), the runner's arrays, no-entity systems without tables, and
`Engine.systems(phase)`. Test phase descriptors are hand-written subclasses of `PhaseDescriptor` in the tests; once
step 2 has merged, the generated shipped ones are also on the test class path.

## Step 2: processor (`ecs-processor`)

- **`PhaseStep`** (annotation types marked `@PhaseAnnotation`): the milestone's phase checks (no `before`/`after`
  entry; `group` not a group; entries naming another group's phase, another group, or an annotation that is neither;
  marked both group and phase); generation of `$X$$Phase`; phase cycles among the phases visible in the compilation.
- **`RetentionStep`** (types marked `@GroupingAnnotation`, `@PhaseAnnotation`, `@AspectAnnotation`, used or not):
  `@Retention(SOURCE)` is an error on the annotation type.
- **`HostStep`**: a system method is one carrying a group or a phase annotation (`metaAnnotations` gains
  `@PhaseAnnotation`); a phase from a class file needs its `$X$$Phase` beside it (`Elements.getTypeElement`), else an
  error on the method naming the phase. It learns:
  - the kind rule: no-entity when no non-`@Nullable` component parameter and no requirement; `@EntityId` on a
    no-entity system, only-`@Nullable` components without a requirement, and exclusions without a requirement are
    errors (the Milestone 3 messages reworded to the kind rule);
  - `@Interval` (positive and finite);
  - unique system names per class (overloads and other phases included), reported on the later method;
  - one group or phase annotation per method;
  - `@Before`/`@After` (repeatable, through `ProcessingContext.annotations`, containers included): every check of the
    milestone's test requirements, for targets in source and in class files, reported on the annotation
    (`attribute("method")` when the method is at fault).
- **A misplaced-annotation step** (`@Interval`, `@Before`, `@After`, `@Before.List`, `@After.List`) reports them on
  a method with no group or phase annotation, as Milestone 2 does for `@Flush`.
- **Ordering cycles within one compilation**: every host's constraints and every visible phase are gathered across
  rounds; at `processingOver` the graph (the runtime's, without keys) is searched for cycles, each reported once on
  the first system of the cycle by (host, declaration index), its message naming the cycle in order.
- **Generation**: no-entity and interval systems, and the contribution's `withPhase`, `withInterval` and
  `withConstraints`, as in the contract.
- **Tests**: the milestone's processor tests, in `ecs-processor/src/test`, the runtime types declared in the test
  stubs (`Interval`, `Before`, `After`, `PhaseAnnotation`, the shipped groups and phases with hand-written
  `$X$$Phase` stubs, `PhaseDescriptor`, `OrderingConstraint`, `SystemInfo`'s new methods); class-file targets
  through a separate compilation, as `SeparateCompilationTest` does.

## Step 3: end to end (`ecs-tests`)

- The ordering example (`Movement`, `Combat`, `Effects`, `Spawning`, `Followers`, `LateUpdate`, `Targeting`,
  `Follower`) in its own package, `be.imgn.ecs.tests.ordering`, in the shipped groups; the `@Simulation` hosts of
  Milestones 1–3 stay as they are (decision 6). A recording service observes the order; the class-path-order test
  runs the same contributions in two `IsolatedFixture` loaders with reversed class paths.
- Interval systems with the milestone's exact cadences, no-entity systems with every parameter kind, the shipped
  lifecycle, `engine.systems(PreUpdate.class)`, the flush cases, the immediate-store ISE.
- One separately compiled test per engine-build row, through `IsolatedFixture` (extended to compile a module against
  the classes of another and to load several).
- Compile-error tests that need the runtime annotations.
- `ZeroAllocationTest` extended with the milestone's workload, counted per thread, exactly 0 bytes.

## Step 4: benchmarks (`ecs-benchmarks`)

- **New:** `NoEntitySystemBenchmark`, `IntervalSystemBenchmark`, `PhasedGroupBenchmark`, `OrderBenchmark`, with the
  milestone's workloads, methods, baselines and thresholds, each tick benchmark with its allocation test in
  `src/test`. `OrderBenchmark` builds `Schedule` from synthetic `SystemInfo`s and descriptors directly: `Schedule` is
  a public class of `be.imgn.ecs.internal` (not exported), and the benchmarks run on the class path, where it is
  accessible.
- **`IterationBenchmark`** gains `@Param phased`, with `PreUpdate`/`PostUpdate` hosts and two constraints.
- **The report tool** learns the new ratios and thresholds, and `OrderBenchmark`'s time threshold.
- **Non-regression:** `IterationBenchmark` (`phased = false`), `GroupOverheadBenchmark` and `CommandsBenchmark` on
  the build before this milestone and after, same machine and settings: after / before ≥ 0.95, since the group runner
  and the system classes change.
- **Full run:** the same machine and JMH settings as Milestone 3. Results go to `docs/benchmarks/milestone-4.md`.

## Step 5: records

- `docs/benchmarks/milestone-4.md`, `docs/PROGRESS.md`.
- A decision record `processor-on-ecs.md` (the reactor outcome, decision 1), and [DECISIONS.md](../DECISIONS.md)
  lines for the decisions below that the existing records (`scheduling`, `system-ordering`, `group-phases`,
  `system-kinds`) do not cover.
- The milestone's API sketch amended where the code differs.

## Decisions taken by this plan

1. **`ecs-processor` runs on `ecs`'s main compilation**, generating the four shipped phase descriptors; the
   hand-written fallback is not needed. A test-scope dependency gives the reactor order; the processor is appended
   to the `default-compile` execution only, since on `ecs`'s test sources it fails (it generates again what the
   tests write by hand). Verified with `-pl ecs -am` from a repository without `be.imgn.ecs` artifacts.
2. **Ordering metadata through `with...` copies** (`withPhase`, `withInterval`, `withConstraints`), as Milestone 3's
   `withAspect`, not a longer constructor: Checkstyle's `ParameterNumber` limit is 7.
3. **The interval prelude renames the tick's delta** (`tickDelta`) and binds the local `delta` to the amount, so the
   loop or call after it is generated exactly as for a system without `@Interval`.
4. **Keyless nodes before keyed ones**: a ready entry or exit node is released before any ready system, which is
   what "released as soon as they are ready" requires; the order then depends only on keys and edges.
5. **Compile-time cycle detection runs at `processingOver`** over everything the compilation saw, so a cycle split
   over hosts processed in different rounds is still found; each cycle is reported once.
6. **The ordering example lives in `be.imgn.ecs.tests.ordering`**, with the milestone's host names: the existing
   `Movement` and `Combat` of `ecs-tests` run in `@Simulation` and back Milestones 1–3's exact tests, which moving
   `collide` to `@Update` would change.
7. **`PhasedGroupBenchmark` is mixed-shape** (`library` / `shapeBaseline`), its components alternating between the
   two shapes; `NoEntitySystemBenchmark` has no shape and uses the accessor names alone.
8. **No graph at tick time**: `Schedule` exists only during engine build; the group keeps Milestone 2's flat arrays.

## Exit

- `./mvnw clean verify` passes from a local repository holding no `be.imgn.ecs` artifact, and so does
  `./mvnw -pl ecs -am verify`.
- Every test the milestone lists passes; every processor check has its compile-error test.
- Every allocation test reads exactly 0 bytes.
- Every benchmark meets its threshold, and the non-regression ratios hold.
- An implementation review by a separate agent, its blockers and majors fixed.
