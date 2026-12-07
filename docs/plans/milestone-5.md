# Plan: Milestone 5

Implements [Milestone 5](../milestones/milestone-5.md) (handles, activation and standalone systems) on the Milestone 4
code. The milestone document is the specification; this plan settles how, and the details the milestone leaves open.
It was written while Milestone 4 was being implemented, against [Milestone 4's plan](milestone-4.md); where Milestone
4's code ends up different (the runner's loop, `Schedule`'s inputs, the misplaced-annotation step), the owning step
adapts this plan to it and records the difference.

## Order of work

Milestone 5's branches start once Milestone 4 is complete on `ecs-design`, its review fixes included. Four branches
off `ecs-design`, each a worktree under `.claude/worktrees/`, squashed and merged back in this order:

1. `m5-runtime` (step 1) and `m5-processor` (step 2), started in parallel. `m5-runtime` merges first: it adds
   `GeneratedSystem(SystemInfo, Object)` beside Milestone 1's `GeneratedSystem(SystemInfo)`, which it keeps for the
   generated code of the moment, moves every hand-written subclass (`ecs` tests, `ecs-benchmarks`) to the new
   constructor, and accepts a `null` group in `SystemInfo`; so `./mvnw clean verify` passes on it alone.
   `m5-processor` builds against the contract with its test stubs; before its final verify it merges `ecs-design`
   (with `m5-runtime`) into itself, generates `super(info, host)` and removes the one-argument constructor from
   `GeneratedSystem`, the one runtime file it touches, so it merges green with no in-between state.
2. `m5-e2e` (step 3), after both: end-to-end tests and `ZeroAllocationTest`.
3. `m5-bench` (step 4), after both, in parallel with step 3: the benchmarks, their allocation tests and the reruns.
4. Step 5 (records) on `ecs-design`.

`./mvnw clean verify` passes on each branch before it merges, and on `ecs-design` after each merge.

### Plan check amendments

The [plan check](../reviews/milestone-5-plan-check.md) found no blocker; these points override the steps below:

- The engine-build checks (in `Schedule` or wherever Milestone 4 put them) see every `SystemInfo`, standalone ones
  included: a host is present when any of its systems is, and a precise target that is standalone fails with the
  standalone message naming both systems. Only the graph's nodes exclude standalone systems; the phase and descriptor
  checks and the known-group-key rule skip a `null` group.
- Until step 2 generates `super(info, host)`, `GeneratedSystem`'s host is `@Nullable` and engine build accepts a null
  bean for systems built through the old constructor; step 2 makes it non-null when it removes that constructor.
- A system's own tick goes through a shared helper taking (system, buffer), with the active flag checked outside it
  and a failure discarding only that system's buffer; the group loop Milestone 4 tuned stays as it is, and the reruns
  of its benchmarks gate any change.
- Step 2 lists every `HostStep` place that must treat `@Standalone` as a system: host discovery, `systemMethods`,
  `checkAspectAnnotations`, and `SystemChecker`'s misplaced-parameter checks (`@Delta`, `@EntityId`), each with a
  compile-error or generation test on a standalone system.
- An activation operation's operand is unused (0); its slot indexes the `switches` side array, whose entries are
  cleared when the buffer is cleared, so it holds no system past its tick. The run-boundary unit test sets the
  following add's entity handle equal to the field that carries the activation's index.
- `SystemInfo` rejects `flush = true` with a `null` group (`IllegalArgumentException`).

## Contract between generated code and the runtime

Steps 1 and 2 run in parallel, so they share these signatures exactly. Everything else is the owning step's choice.

```java
// be.imgn.ecs
@Retention(CLASS) @Target(METHOD) public @interface Standalone {}

// be.imgn.ecs.spi
public abstract class GeneratedSystem {
    protected GeneratedSystem(SystemInfo info, Object host);   // NPE on null; Milestone 1's constructor is removed
    public final Object host();                                // the host instance; read once, at engine build
}
public final class SystemInfo {
    // Milestone 1's two constructors, whose group parameter becomes @Nullable: null for a standalone system
    public SystemInfo(String host, String method, int declarationIndex, @Nullable String group, String... components);
    public SystemInfo(String host, String method, int declarationIndex, @Nullable String group, boolean flush,
            String... components);
    public @Nullable String group();
    public @Nullable String phase();          // null when group() is null
    public SystemInfo withPhase(String phase);  // ISE when group() is null
    // withAspect, withInterval: unchanged; withConstraints: ISE when group() is null and constraints are given
}
```

Generated system classes, grouped or standalone, pass their host up:

```java
public $Navigation$$rebuildPaths$$System(SystemInfo info, Navigation host, int id0, int id1) {
    super(info, host);
    this.host = host;
    ...
}
```

A standalone system's contribution passes `null` as the group and chains no `withPhase` or `withConstraints` (the
processor rejects `@Before`, `@After` and `@Flush` on it); `withAspect` and `withInterval` apply as for any system:

```java
var info0 = new SystemInfo("game.Navigation", "rebuildPaths", 0, null, "game.Position", "game.Obstacle");
```

Overload resolution is unambiguous: the `boolean flush` overload never applies to a `String` fifth argument or to
none. The engine recognizes a standalone system by `info.group() == null`.

## Step 1: runtime (`ecs`)

### Public API (`be.imgn.ecs`)

- **`Standalone`**, documented as the third way to declare a system. The package documentation adds it with an
  example; the docs of `Standalone`, `GroupingAnnotation` and `PhaseAnnotation` each list the three ways (a group
  annotation, a phase annotation, `@Standalone`), say there is no `@System` annotation and why, and link to the
  package documentation.
- **`Activatable`**, **`SystemHandle<H>`**, **`HostHandle<H>`**: sealed as in the milestone's sketch, permitting
  `be.imgn.ecs.internal.SystemView` and `HostView`. Their docs state the check order of `tick` and the in-tick rule of
  `activate`/`deactivate`.
- **`Engine`**: `system(host, method)` (NPE, IAE naming `host#method` when absent or when the bean is not an instance
  of `host`, which happens only across class loaders), `hasSystem(host, method)` (NPE; never IAE), and `systems`
  throwing IAE for `Standalone.class` (message pointing at `engine.system(host, method)`). Lookups have no tick check.
- **`SystemGroup.host(Class<H>)`**: IAE when the host has no system in the group.
- **`Commands.activate`/`deactivate`**: NPE, then the recording check (ISE), then the engine check (IAE: a handle of
  another engine, compared by world, since an engine has one world), then the record.

### SPI (`be.imgn.ecs.spi`)

- `GeneratedSystem(SystemInfo, Object)` and `host()`; Milestone 1's constructor stays until step 2 removes it (Order
  of work).
- `SystemInfo`: the nullable group and the `phase()`, `withPhase`, `withConstraints` rules of the contract.

### Internal (`be.imgn.ecs.internal`)

- **Active flags.** Each group's runner holds a `boolean[] active` beside its flat system array, all `true` at engine
  build. The loop reads `active[i]` once per system: when it is false, the system's recording flag and `run` are
  skipped; the flush indices are applied as before, whatever the flag. An interval system does not run, so its
  accumulator does not grow. No schedule is rebuilt.
- **Entries.** Engine build creates one `SystemEntry` per system (grouped or standalone): the system, its buffer
  (nullable), the `boolean[]` holding its flag and its index there (its group's array; a one-element array of its own
  for a standalone system), a one-element `CommandBuffer[]` for its own flush, and its preallocated
  `Optional<SystemGroup>`. The engine indexes them in a `HashMap<String, SystemEntry>` keyed `host + "#" + method`
  (unique per class from Milestone 4 and this milestone's processor check). Each group keeps a map from host binary
  name to the indices of the host's systems in its array, in every phase.
- **Views.** `SystemView<H>` (entry, bean) and `HostView<H>` (group, indices, bean) are final; `equals`/`hashCode` by
  entry, and by (group, host name). Both implement the package-private `Switch` (`void set(boolean active)`,
  `WorldImpl world()`), which command buffers apply. `activate()`/`deactivate()` throw ISE while `world.ticking()`,
  and are allowed while a cursor opened between ticks is open; `HostView.isActive()` is true when every flag of its
  indices is.
- **A system's own tick** (`SystemView.tick`): the group tick's checks in the same order (delta IAE, tick running ISE,
  open cursor ISE), then `if (!active[index]) return;`, then exactly a group tick of one system: ticking on, the
  buffer's recording flag around `run`, the flush of its one-element array at the end, discard and rethrow on failure,
  ticking off in `finally`. It allocates nothing.
- **Standalone systems** are created, matched to tables and given buffers like any system, and indexed for handles,
  but they are never passed to `Schedule` and belong to no group.
- **Command buffers.** Two operations, recorded with the `Switch` in a side array `Object[] switches` (growing by
  doubling, keeping its capacity, overwritten on reuse) indexed by the operation's slot:
  `CREATE = 0, DESTROY = 1, ACTIVATE = 2, DEACTIVATE = 3, ADD = 4, REMOVE = 5`, `OP_BITS = 3`. The run detection of
  `apply()` keeps `>= ADD` for the operations that join a run, and only `CREATE` or an add or remove opens one: an
  activation operation is a run of one (its operand, the slot, could otherwise equal a following add's entity).
  Applying sets the flags; activation operations are discarded with their buffer like the rest. `world.commands()`
  records them while a cursor is open and applies them at the last close, as Milestone 3 does for the rest.
- **Engine-build check**: a precise constraint whose target is present but standalone fails, naming both systems
  ("... names c.D#n, which is @Standalone: standalone systems are not ordering targets"). A host-level target whose
  systems in the group and phase are all standalone fails with Milestone 4's "no system in the group and phase"
  message, since standalone systems are not counted there.

### Unit tests

The milestone's runtime unit tests, in `ecs/src/test`, with hand-written systems on the new constructor: views (the
cast check, `equals`/`hashCode` for both, the preallocated `Optional`), host-handle state, the in-tick guard,
activation operations in record order (activate then deactivate of one target in one buffer, host handles), a
handle of another engine rejected at record time, an activation operation followed by an add on entity handle equal
to its slot, the check order of `handle.tick` and `SystemGroup.tick` (bad delta inside a tick, bad delta with a cursor
open, bad delta while inactive), the runner skipping inactive systems while keeping flush indices, the
standalone-target engine-build check, and `engine.systems(Standalone.class)`.

## Step 2: processor (`ecs-processor`)

- **Discovery**: `HostStep` lists `be.imgn.ecs.Standalone` in `annotations()` beside its group and phase
  meta-annotations, so a host whose only systems are standalone is found and gets a contribution. A standalone method
  is a system method in every check that asks (the kind rule, parameters, `@Interval`, unique names).
- **Checks**, each with its compile-error test:
  - `@Standalone` with a group annotation, with a phase annotation;
  - `@Standalone` with `@Before`, with `@After` (containers included), with `@Flush`, each reported by `HostStep` on
    the annotation; Milestone 4's misplaced-annotation step and `@Flush`'s misplaced check skip `@Standalone` methods,
    so each case gets one error;
  - a precise `@Before`/`@After` naming a standalone system, in the same class and another, from sources and class
    files (`@Standalone` read on class-file methods, `CLASS` retention);
  - a host-level constraint counts only grouped systems in the constraining system's group and phase: a class whose
    systems there are all standalone gets Milestone 4's error, from sources and class files; a class with grouped and
    standalone systems compiles, and its contribution records the constraint for the runtime to order the grouped
    ones;
  - the unique-name check covers standalone methods (a standalone and a grouped `m`; two standalone overloads).
- **Cycle detection** at `processingOver` ignores standalone systems (they have no edges).
- **Generation**: `super(info, host)` in every generated system class; a standalone system's `SystemInfo` with a
  `null` group, no `withPhase`, no `withConstraints`. Interval and no-entity standalone systems use Milestone 4's
  generation unchanged.
- **Tests**: the milestone's processor tests, the stubs gaining `Standalone`, the new `GeneratedSystem` constructor and
  the nullable group; expected generated sources in the existing generation tests updated to `super(info, host)`.
  Standalone per-entity, no-entity and interval systems generate warning-free classes identical in shape to the
  grouped ones (`-Xlint:all -Werror`), compared to the same method declared with a group annotation.

## Step 3: end to end (`ecs-tests`)

Every end-to-end test of the milestone, in a package of its own, `be.imgn.ecs.tests.activation`, with hosts in the
shipped `@Update` group so Milestones 1–4's exact tests keep their hosts:

- Lookups: grouped and standalone handles; `bean()` for a `@Singleton` host (the instance injected elsewhere), and the
  subclass instance under an `Injector.builder()` override; `group()`; unknown host or method; `hasSystem`; a lookup
  with a class that is not the system's host (a subclass of it); `SystemGroup.host` on a group without the host;
  lookups from a system during a tick.
- Toggling between ticks (also with a cursor open), host handles over every phase of one group and none of another;
  in-tick ISE from a system and from a system's own tick; `commands.deactivate` of a later system (runs; stopped by a
  `@Flush` between them); a deactivated `@Flush` system still flushing; `commands.activate` of a system of another
  group and of a standalone system; a throwing system discarding its activation operations;
  `world.commands().deactivate(handle)` applied at the last cursor close.
- Interval systems: deactivated for several ticks, resuming with their accumulator; own tick and group tick feeding
  one accumulator.
- `handle.tick`: every case of the milestone's list, the frozen-structure ISEs and the failure recovery included.
- Separate compilation through `IsolatedFixture`: a precise target recompiled as `@Standalone`, and a host-level
  target host recompiled with only standalone systems, each failing engine build with its message.
- The order property: interleaved hosts (constraints and tie-break mixed), many ticks with a random subset inactive
  (fixed seed), recording the remaining systems in the defined order.
- `engine.systems(Standalone.class)`.
- `ZeroAllocationTest` extended with the milestone's loop (handles looked up before the window), exactly 0 bytes.

## Step 4: benchmarks (`ecs-benchmarks`)

- **New:** `ActivationBenchmark`, `SystemTickBenchmark`, `ToggleBenchmark`, with the milestone's workloads, methods,
  baselines and thresholds, each with its allocation test in `src/test` (exactly 0 bytes per thread).
  `ActivationBenchmark`'s marginal cost and its error, and `SystemTickBenchmark`'s fixed cost, are computed by the
  report tool, which also learns the new ratios and thresholds.
- **Reruns**, keeping their gates: `GroupOverheadBenchmark` (≥ 0.90), `NoEntitySystemBenchmark` (≥ 0.90),
  `PhasedGroupBenchmark` (≥ 0.95).
- **Non-regression:** `IterationBenchmark`, `GroupOverheadBenchmark` and `CommandsBenchmark` on the build before this
  milestone and after, same machine and settings: after / before ≥ 0.95, since the runner gains its flag read and the
  buffer's operation codes change.
- **Full run:** the same machine and JMH settings as Milestone 4. Results go to `docs/benchmarks/milestone-5.md`.

## Step 5: records

- `docs/benchmarks/milestone-5.md`, `docs/PROGRESS.md`.
- [DECISIONS.md](../DECISIONS.md) lines, and amendments to `standalone-systems`, `unified-system-handles` and
  `system-handles` for the decisions below that they do not cover.
- The milestone's API sketch amended where the code differs.

## Decisions taken by this plan

1. **The flag lives in the runner's `boolean[]`**, shared by the group tick, the system's own tick and the handles,
   not in `GeneratedSystem`: the loop already indexes its arrays by `i`, and the system stays free of engine state.
2. **A standalone system is `group == null` in `SystemInfo`**, through the existing constructors, not a marker group
   name or a new copy method: the milestone's sketch asks for a nullable `group()`, and the contribution stays one
   expression.
3. **`GeneratedSystem(SystemInfo)` is removed only when the processor generates the new form**, so every branch
   builds on its own (Order of work).
4. **Activation operations share the buffer's arrays** with codes below `ADD` and a side array of targets, so record
   order with structural operations is kept for free and the apply loop needs one more branch, never taken on the
   structural path; component ids lose one bit (below 2^28), far beyond any real count.
5. **Another engine's handle is recognized by its world**: an engine has exactly one world, and the buffer already
   holds it.
6. **`engine.system` with a class that is not the generated host** fails as an unknown system (its binary name keys
   nothing), and a bean that is not an instance of the class (another class loader) fails with IAE, never
   `ClassCastException`.
7. **Each system's own tick reuses the group tick's code path over a one-element array**, so its failure semantics
   cannot drift from the group's.
8. **The end-to-end hosts live in `be.imgn.ecs.tests.activation`**, as Milestone 4's ordering example lives in its
   own package.

## Exit

- `./mvnw clean verify` passes from a local repository holding no `be.imgn.ecs` artifact.
- Every test the milestone lists passes; every processor check has its compile-error test.
- Every allocation test reads exactly 0 bytes.
- Every benchmark meets its threshold, the reruns keep their gates, and the non-regression ratios hold.
- An implementation review by a separate agent, its blockers and majors fixed.
