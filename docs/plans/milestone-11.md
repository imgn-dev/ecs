# Plan: Milestone 11

Implements [Milestone 11](../milestones/milestone-11.md) (parallelism) on the Milestone 10 code. The milestone document
is the specification; this plan settles how, and the details the milestone leaves open. It was written while
Milestones 4 and 5 were being finished, against the plans of Milestones [5](milestone-5.md) to [10](milestone-10.md);
where their code ends up different (Milestone 5's active flags, own tick helper and standalone metadata, Milestone 6's
value uses and slots, Milestone 7's counter, `begin()` and windowed queries, Milestone 8's `Flusher` rounds, passes,
`drain()` and observer guard, Milestone 9's `RelationStore`, Milestone 10's spawn side array), the owning step adapts
this plan to it and records the difference.

## Order of work

Milestone 11's branches start once Milestone 10 is complete on `ecs-design`, its review fixes included. Four branches
off `ecs-design`, each a worktree under `.claude/worktrees/`, squashed and merged back:

1. `m11-runtime` (step 1) and `m11-processor` (step 2), started in parallel. **`m11-runtime` merges first.** On its
   own it passes `./mvnw clean verify`: no processor emits `withAccess` yet, so every system keeps the default access,
   and no existing test configures workers. The processor cannot pass alone: its generated code calls
   `SystemInfo.withAccess`, `SystemAccess` and `GeneratedSystem`'s `@Parallel` entry points, which only the runtime
   has. So, as in Milestones 7 and 8, before its final verify `m11-processor` merges `ecs-design` (with the runtime)
   into itself; until then its own tests compile against stubs of the contract below.
2. `m11-e2e` (step 3), after both: end-to-end tests, the second `ecs-tests` run with 3 workers, the `@Writes`
   additions to fixtures, and `ZeroAllocationTest`.
3. `m11-bench` (step 4), after both, in parallel with step 3 for writing code; its scaling, false-sharing and
   padded-against-unpadded runs wait until `m11-e2e` has merged and no other branch builds (see Step 4).
4. Step 5 (records) on `ecs-design`.

`./mvnw clean verify` passes on each branch before it merges, and on `ecs-design` after each merge.

### Plan check amendments

The [plan check](../reviews/milestone-11-plan-check.md) found one blocker, fixed here; these points override the steps
below:

- **Parked slots** are read and written through an array-element `VarHandle` with volatile access (`setVolatile` /
  `getVolatile`), on both sides of the park handshake, in ticks and between ticks. The liveness test also runs with the
  spin bound set to 0 (a package-private seam), so the park path is exercised.
- **Unpadded build:** the padding superclasses live in their own source roots, `src/padded/java` by default and
  `src/unpadded/java` under `-Punpadded`; the profile excludes the JOL layout test.
- **Core count:** the build runs in a Linux VM where `nproc` is 10 and no core types are visible; C = 10 and the gated
  P are 1, 2, 4 and 8. This deviation from "C is read on the host" is recorded in `parallel-scheduler.md`.
- **Scheduler state** is one engine-wide `ParallelTick`, with a current-graph reference written before the opening
  release and arrays sized to the largest graph; one-node ticks share it.
- **Sequential runner untouched:** a separate runner is chosen at engine build when there are workers and a
  `@Parallel` node; otherwise `SystemGroupImpl`'s loop stays byte-identical.
- **Wake and join:** publishing k roots wakes k − 1 workers. A worker parking inside a tick leaves the tick first and
  re-joins by CAS when it wakes. Both are recorded as milestone amendments in step 5.
- **Padding coverage:** the `Cursor` state of per-participant cursors is padded too.
- **Liveness test:** 1 ms gaps only every 1,000th tick, to keep `verify` short.
- **Limit fields:** `Table` and `CommandBuffer` compare against `.length` today; moving to a limit field changes every
  append, and the non-regression run covers it.
- **More unit tests:**
  - R = 0 calls `openNode` once and never `prepareChunks`;
  - chunk boundaries are fixed for a given R and P;
  - `Queries.end` runs after a chunk throws;
  - the layout check covers a generated system class.
  - The benchmarks' allocation tests use a recording `ThreadFactory` to get the worker thread ids.
- **Chunk claiming** reads the counter first and increments only below the chunk count.
- **Fixtures for the three-worker `ecs-tests` run** declare every shared state they touch (recorders, `World` reads,
  stores kept in host fields).
- **Buffer allocation:** per-chunk buffers are allocated on the loop thread, unlike vision §7.11's "each worker
  allocates its own". This is recorded in `parallel-scheduler.md`.
- **Benchmark plan, cut to about 4–5 hours with every gated cell kept:**
  - Padded and unpadded forks alternate inside the main runs, three each; the padded forks also serve the scaling and
    false-sharing gates.
  - P = 1 is measured once per workload and shape and reused for every P.
  - Report-only cells run with one fork: idiomatic loops, P = 10, `breakEven` at P = 1 and 4 only, unpadded
    baselines, `OrderBenchmark` and the p99 figures.
  - No JMH allocation profiling.
  - Earlier milestones' benchmarks run once, with only `IterationBenchmark` on the alternating protocol, and only
    cells within their error are rerun.

## Contract between generated code and the runtime

Steps 1 and 2 run in parallel, so they share these signatures exactly. Everything else is the owning step's choice.

```java
// be.imgn.ecs
@Retention(CLASS) @Target(METHOD) public @interface Reads { Class<?>[] value(); }
@Retention(CLASS) @Target(METHOD) public @interface Writes { Class<?>[] value(); }
@Retention(CLASS) @Target(METHOD) public @interface Parallel {}

public final class EngineConfig {                  // Milestone 1, plus (each returns a changed copy):
    public EngineConfig workers(ThreadFactory threadFactory);             // NPE
    public EngineConfig workers(ThreadFactory threadFactory, int count);  // NPE; IAE if count < 0
    public EngineConfig parallel(Class<? extends Annotation> group, boolean parallel);   // NPE; later call wins
}                                                  // read by the engine through ApiAccess, no public getters

public interface Engine extends AutoCloseable {    // Milestones 1 to 10, plus:
    @Override void close();                        // idempotent; ISE inside a tick or from an observer
}

// be.imgn.ecs.spi
public record SystemAccess(List<String> reads, List<String> writes, boolean declared, boolean groupParallel,
        boolean parallel) {}                       // lists copied (List.copyOf); NPE on null; keys are binary names

public final class SystemInfo {                    // Milestones 1 to 10, plus:
    public SystemInfo withAccess(SystemAccess access);   // copy; NPE
    public SystemAccess access();                  // default: no keys, not declared, groupParallel true, not parallel
}

public abstract class GeneratedSystem extends SystemPadding {   // SystemPadding: package-private, 128 byte fields
    public final int tableCount();                 // engine-only: the matching tables, for chunk planning
    public final Table table(int index);           // IOOBE outside [0, tableCount())
    // @Parallel systems only: generated overrides; the base methods throw UnsupportedOperationException
    public GeneratedSystem newWorkerInstance(EngineContext context);
    public boolean openNode(float delta);
    public void prepareChunks(GeneratedSystem primary);
    public void run(Table table, int fromRow, int toRow, Commands chunkCommands);
}
```

**What the processor puts in `SystemAccess`** (the engine adds value access from Milestone 6's `ValueUse`s itself):

- `writes`: every component parameter without `@Read` (`@Nullable` ones included), the component of every writable
  `Store<C>` and `RelationStore<C>` parameter, every `@Writes` key; in that order, without duplicates.
- `reads`: every `@Read` component parameter, every component of the method's aspect `all` and `any` (the aspect
  annotations, `@Changed`/`@Added` folded in by Milestone 7) that is not a parameter, every component of each `Query`
  parameter's `all` and `any`, the component of every `@Read Store<C>` and `@Read RelationStore<C>`, every `@Reads`
  key; a key already in `writes` is left out (writing implies reading). Excluded components (`none`) are not access:
  the structure is frozen during a tick, so excluding reads no value. `Commands`, `World` and `@EntityId` add nothing.
- `declared`: the method carries `@Reads` or `@Writes`, even with an empty array (`@Reads({})` lifts a no-entity
  system's exclusivity).
- `groupParallel`: the `parallel` element of the system's group annotation (for a phase system, of the phase's group),
  read from source or class file; `true` for a standalone system.
- `parallel`: the method carries `@Parallel`.

The contribution chains `.withAccess(new SystemAccess(List.of(...), List.of(...), declared, groupParallel, parallel))`
last, after Milestone 4's copies, on every system (grouped or standalone).

**Generated `@Parallel` system** (`Bleeding.bleed(Health, @EntityId long, Commands)`, simplified): the generated
`run(float delta)` stays exactly as Milestones 1 to 10 generate it (the path without workers). Added:

```java
private float nodeDelta;                     // plus, when used: nodeStart, nodeSince, one field per value read
@Override
public boolean openNode(float delta) {
    // Milestone 4's interval prelude, on this (primary) instance's accumulator: `return false;` when it does not fire
    nodeDelta = delta;                       // the amount, for an interval system
    // nodeStart = begin(); nodeSince = since();    when the system calls begin() (Milestone 7)
    // nodeCamera = slot0.get(); + Milestone 6's null check, per consumed value
    // Queries.begin(q0) or Queries.begin(q0, nodeSince, nodeStart), per Query parameter
    return true;
}
@Override
public void prepareChunks(GeneratedSystem primary) {
    var node = ($Bleeding$$bleed$$System) primary;
    nodeDelta = node.nodeDelta;              // every node field, then this instance's Queries.begin calls
}
@Override
public void run(Table table, int fromRow, int toRow, Commands chunkCommands) {
    // Milestones 1 to 10's per-table body over rows [fromRow, toRow): column lookups, presence locals, the filtered
    // table skip and row test, the stamping body with its finally (latest stamps raised per chunk); node fields in
    // place of delta, start, since and values; chunkCommands wherever the method takes Commands;
    // Queries.reset(qN) after each user call
}
@Override
public GeneratedSystem newWorkerInstance(EngineContext context) {
    var commands = context.commands(info());   // the inert buffer
    return new $Bleeding$$bleed$$System(info(), host, id0, commands /* , new $C$$Store(context.stores(),
            context.storeComponentId(info(), "..."), true, commands), context.query(info(), ...), slot0 */);
}
```

`newWorkerInstance` passes this instance's component ids and value slots, and gets stores, queries and the buffer from
the per-participant context (the aspect arrays of each `Query` are repeated as constants). The engine reaches an
instance's queries without generated help: each context records the `Query` objects it handed out, per instance.

## Step 1: runtime (`ecs`)

### Public API (`be.imgn.ecs`)

- `Reads`, `Writes`, `Parallel`, documented with the access rules, the parallel contract (vision §7.11 "Access":
  state the engine cannot see must be declared), the chunk and buffer rules, and the documented misuses.
- `EngineConfig.workers` (both), `parallel`; the package documentation gains a "Parallelism" section: switching it on,
  groups, access, `@Parallel`, failures, `close()`. `Engine extends AutoCloseable`; `close()` documented.

### SPI (`be.imgn.ecs.spi`)

- `SystemAccess`, `SystemInfo.withAccess`/`access()`, `GeneratedSystem`'s four entry points, `tableCount()`,
  `table(int)`, and its package-private padding superclass `SystemPadding` (128 `private byte unusedNNN` fields: Error
  Prone's `UnusedVariable` exempts the `unused` prefix and Checkstyle's `VisibilityModifier` sees private fields; if
  either still objects, the fields are read by a package-private `paddingChecksum()` that the layout test calls, never
  a suppression).

### Internal (`be.imgn.ecs.internal`)

- **Access and conflicts** (`Access`, at engine build): keys interned to ints; per system a read set and a write set
  (bit sets), plus value access (a provider writes, a consumer reads, the value annotation's binary name as key) and
  an exclusive flag (no-entity, not `declared`; value access never clears it). Two systems conflict when they share a
  host, when either is exclusive, or when one writes a key the other reads or writes.
- **The full graph** (`ParallelGraph`, per parallel group, at engine build): `Schedule` gains `graph(group)`, the
  group's nodes in the defined order with the keyless phase entry and exit nodes kept (node kind, system index or
  `-1`) and its ordering, phase and barrier edges; `ParallelGraph` adds a conflict edge from each system to every
  later conflicting system, then reduces the graph transitively (reachability bit sets in reverse topological order),
  and stores it flat: successor arrays (CSR), the initial predecessor counts (`int[]`), the roots, and per node its
  kind (system, keyless, `@Parallel`). Keyless nodes complete inline when they become ready.
- **Workers** (`Workers`, one per engine): created at engine build after the schedule, when the configured or computed
  count (`availableProcessors() - 1`, read then) is above 0; each thread from the factory is checked (`null`, virtual,
  not in state `NEW`: `IllegalStateException` naming the factory's fault), started, then asked to create its worker
  instances of every `@Parallel` system, **one worker at a time** while the loop thread waits, so the world's
  registrations (queries' table listeners, masks) are never concurrent. Any failure stops and joins every started
  worker before engine build rethrows. `close()` (and `@PreDestroy`) sets the stop state, unparks every worker and
  joins them; idempotent; `IllegalStateException` inside a tick or from an observer.
- **Per-participant contexts**: an `EngineContext` per worker, used only during its instance creation (then closed:
  any call throws `IllegalStateException`): component ids, world, store support and value descriptors as the engine's
  context; `commands(member)` returns the engine-wide inert buffer's `Commands` (never recording, never flushed);
  `query(...)` (both overloads) creates a new parameter query and records it for the instance being created.
- **Group runners**: a group is parallel when workers exist and its effective flag is set (`EngineConfig.parallel`
  override, else the systems' common `groupParallel`). Engine-build checks: systems of one group with different
  `groupParallel` fail, naming the group and two systems; `parallel` given a phase (`Schedule.groupOf`) fails; given an
  unknown annotation, no effect. A parallel group ticks through `ParallelGroupRunner`; any other group keeps
  Milestone 4's flat loop (Milestone 5's active flags, flush indices), where a `@Parallel` node, when workers exist,
  runs as a one-node tick; a system's own tick of a `@Parallel` system likewise (Milestone 5's shared helper).
- **The scheduler** (`ParallelTick`, shared by parallel groups and one-node ticks), exactly as the milestone's
  *Runtime behaviour*: the clamp check first on the loop thread; reset of the predecessor counts (`AtomicIntegerArray`
  from the `int[]`), the queue slots (`AtomicIntegerArray` sized to the node count, `-1`), `head`, `tail`, the
  remaining counter and the chunk registry; roots published; the join word (epoch, open bit, joined count, in one
  `long` behind a `VarHandle`) opened, then the wake rule. Finding work, completion, the wake rule, the join protocol,
  parking with `-1` between ticks and the interrupt rule as the milestone states. A node is started by the
  participant that takes it: inactive (Milestone 5's flag), `openNode` returning `false`, an interval system that
  does not fire, or zero chunks complete it at once; a `@Flush` node applies its flush on the completing thread.
  Nodes are reached through an internal `Node` interface (run, open, chunk run, complete), so the liveness tests drive
  the scheduler with simulated nodes.
- **Chunks** (`ChunkPlan`, per `@Parallel` node): bounds arrays sized `4P` plus the matching table count, grown only
  when that count grows (tables listener); at open, chunk rows `max(MIN_CHUNK_ROWS, ceil(R / (4 * P)))`, boundaries
  never crossing a table. Starting values: `MIN_CHUNK_ROWS = 1,024` and a spin bound of `2^12` `onSpinWait` rounds;
  step 4 fixes both from `breakEven`, `smallGroup` and `coordination` and records them.
- **Per-chunk buffers**: one `CommandBuffer` per chunk index, owned by the node, with recording set around each chunk
  (cleared in a `finally`); applied in chunk order at the node's place in the flush order (`Flusher` takes a flush list
  in which a `@Parallel` system's entry expands to its used chunk buffers). Capacity follows the milestone: the node's
  largest per-tick total per array, all its chunk buffers grown to it when it rises, an overflowing one to the larger of
  double and that mark. Every array of a chunk buffer, its value tables' column arrays included, keeps its last 128
  bytes unwritten: `CommandBuffer` and `Table` store a capacity limit (`length` minus the reserve, 0 for every other
  buffer and table), so the hot paths compare against a field as today. Buffer ids: the step checks that Milestone 2's
  id table is written only at range resets (end of a flush, a discard, table creation for new chunk buffers) and
  makes it so if not.
- **The change counter**: moves into a padded holder; `advance()` uses the `VarHandle`'s `getAndAdd` when the engine
  has workers and Milestone 7's single-writer increment otherwise, chosen once at engine build (a final field before
  the first tick), so sequential engines keep their cost.
- **Failures**, **flushes on workers**, **the closed engine** (check order delta, closed, tick running, observer, open
  cursor; handles' `activate()`/`deactivate()` and recorded toggles after `close()`): as the milestone states.
  `Queries.end` on every instance's queries begun for a node at its completion and on the failure path.
- **Padding**: padded holders as the milestone lists, each a class hierarchy (`LeftPadding` of 128 bytes, the hot
  fields, a final subclass of 144 bytes), the bytes declared as in `SystemPadding`: `PaddedInt`/`PaddedLong` cells
  (queue `head` and `tail`, remaining counter, each node's chunk and finished counters, the `first` word, the change
  counter), the join word with the failed flag, and `CommandBuffer` and `QueryState` themselves (their cursors,
  `recording` flag and in-use bitmask). Parked slots `long[]` with stride 16, failure slots `Throwable[]` with stride
  32, slot `i` at `(i + 1) × stride`, one extra stride at the end.
- **Unpadded build**: the padding classes' padding fields live in classes of `ecs/src/main/java`; a profile
  `unpadded` in `ecs/pom.xml` builds into `target/unpadded` and compiles field-less copies from `ecs/src/unpadded/java`
  in their place (the compiler plugin's `compileSourceRoots` and `excludes`; if the parent's compiler plugin version
  does not let `compileSourceRoots` be set, the profile adds `build-helper-maven-plugin`'s `add-source`, at the latest
  release from the Versions plugin). It changes no parent setting, is never installed or published, and only step 4
  uses its jar.
- **POMs**: `org.openjdk.jol:jol-core` at test scope in `ecs` and `ecs-benchmarks`, its version a property of the
  root POM set to the latest release (Versions plugin), as the milestone's *Modules* section approves.

### Unit tests

The milestone's runtime unit tests in `ecs/src/test` with hand-written systems and `SystemInfo`s: the conflict rules;
conflict edges following the defined order; transitive reduction against a brute-force closure on random DAGs up to
64 nodes; liveness with simulated nodes (P from 1 to 8, 100,000 ticks, with and without 1 ms gaps, the four
assertions); the wake rule, no unpark from a sequential group without `@Parallel` nodes, none at tick end over 1,000
gapped ticks, an interrupted worker parking (CPU time under 50 ms over 1 s); chunk planning and per-chunk buffers (no
allocation after warm-up, also under the shifting churn; growth only with the table count; recording only during the
chunk; a worker store's `has`/`read` working and its `write` throwing; `Queries.end` on every begun instance); the
padding layout with JOL in this JVM and in a child JVM started with `-XX:+UseCompactObjectHeaders` (the test's own
class or module path, `ProcessBuilder` from `java.home`); worker counts; every failed-build case (virtual, `null`,
started thread, at the first and a later call, `newWorkerInstance` throwing), each leaving no live worker; group
declaration checks; the closed-engine checks and order.

## Step 2: processor (`ecs-processor`)

- **Recognition**: `@Reads`, `@Writes`, `@Parallel` by qualified name, through steps that reject them on methods that
  are not systems (Milestone 4's misplaced-annotation step) and on observers (Milestone 8's exemptions list gains an
  observer-specific error for them).
- **Checks**, each a compile error on the offending element: `@Parallel` on a no-entity system, a provider, an
  observer, a non-system method; `@Parallel` with a writable `Store<C>` or `RelationStore<C>`; `@Parallel` with
  `@Read Store<C>`/`@Read RelationStore<C>` where the system writes `C`; `@Reads`/`@Writes` on an observer or a
  non-system method, a primitive, array or `void` key, the same key in both. A `NOTE` (never a warning: `-Werror`) for
  `@Reads`/`@Writes` on a standalone system. `@Parallel` with `@Flush`, with `@Interval`, on a standalone system:
  accepted.
- **Generation**: the access of the contract, chained on every system; for `@Parallel` systems the node fields,
  `openNode`, `prepareChunks`, the chunk `run` and `newWorkerInstance` as in the contract, reusing the per-table body
  generators of Milestones 1 to 10 with a row range.
- **Tests**: one compile-error test per check (and the `NOTE`), and generated-source tests: access constants for every
  parameter kind and annotation and the group's declaration (source and class file); the four entry points only for
  `@Parallel` systems; a `@Parallel` system with a plain and a change-filtered `Query` (`openNode` and `prepareChunks`
  begin them, the windowed form for the filtered one; the chunk `run` resets after each call); a `@Parallel` writer of
  a tracked component raising latest stamps in the chunk's `finally`; everything warning-free under
  `-Xlint:all -Werror`.

## Step 3: end to end (`ecs-tests`)

- Every end-to-end test of the milestone, in `be.imgn.ecs.tests.parallel`, with 3 workers from a recording
  `ThreadFactory` unless stated: concurrency observed, sequential equivalence (0, 1, 3, 7 workers), the group switch,
  without a factory, `@Parallel` with `@Flush`, provisional handles across chunks and across systems, the empty
  `@Parallel` node, observers on workers, failures (Milestone 7's failed-tick cases included), inactive and
  non-firing nodes, lifecycle, visibility, handles.
- **Both modes**: `ecs-tests` gains a second Surefire execution (`with-workers`) that sets the system property
  `ecs.tests.workers=3` and excludes the JUnit tag `loop-thread`; every test builds its injector through one helper
  that binds `EngineConfig.defaults().workers(factory, n)` when the property is set. Tests whose subject is the loop
  thread (Milestone 1's exact zero-allocation test, assertions that a system or observer runs on the loop thread) are
  tagged `loop-thread`. Fixture systems sharing a test recorder with a system of another host gain `@Writes(K.class)`;
  no assertion changes.
- `ZeroAllocationTest` extended with the milestone's workload: every participant thread's allocated bytes over 2,000
  ticks after 20,000 warm-up ticks sum to exactly zero, with the 2 ms busy-wait every tenth tick.

## Step 4: benchmarks (`ecs-benchmarks`)

- **This machine**: `nproc` reports 10 (aarch64, a Linux VM on Apple silicon); the VM exposes no core types (every
  CPU's capacity is 1024), so C = 10 by the milestone's rule for a machine without core types, stated in the report
  with `availableProcessors()`. Gated P: 1, 2, 4, 8; the default count + 1 (10) reported. The VM may place vCPUs on
  efficiency cores and shares the host: the scaling, false-sharing and padded-against-unpadded runs happen with no
  other build or benchmark on the machine, and a gate missed after one honest perf pass is set from the fair
  measurement and recorded (owner's rule), with the VM's placement named as a cause when the baseline's own speed-up
  shows it.
- **`ParallelScalingBenchmark`** (`be.imgn.ecs.benchmarks.parallel`): the milestone's workloads, shapes, gates and
  hand-written padded baselines (a spin-then-park barrier, the engine's chunk sizes), the idiomatic parallel SoA loop
  reported; `coordination` in `Mode.AverageTime` (`backToBack`) and `Mode.SampleTime` (`afterGap`).
- **`FalseSharingBenchmark`**: both workloads and shapes, the three variants, G1 and Parallel GC, P = 4 and 8. A
  failed gate is not lowered at once: the milestone requires one of the vision's remedies (re-allocating per-worker
  state on its worker after a collection, or padding fields in the generated `$C$$Impl` classes), recorded in a
  decision record, after which the gate must pass; only a gate the remedy still misses falls under the owner's rule.
- **Padded against unpadded**: `./mvnw -pl ecs -Punpadded package` builds the unpadded jar; the same benchmark jar
  runs with its `lib/ecs-*.jar` swapped for it on the class path, alternating with the padded build by Milestone 1's
  non-regression protocol (three forks each); the baselines' `@Param padded` variants run in one session.
- **Allocation tests** (`src/test`): exact per-thread counts on the benchmark thread and every worker, zero for every
  workload, shape and P; an `ecs-benchmarks` unit test applies the padding layout check to the baselines' classes.
- **Sequential paths**: every earlier milestone's benchmark gates rerun without a `ThreadFactory`, and
  `IterationBenchmark`'s non-regression (after/before ≥ 0.95) against the build before this milestone.
  `OrderBenchmark` reports the time of the conflict edges and reduction beside the order (not gated).
- Expected duration: well over a working day of JMH in total; the runs go in the background in one session. Results
  go to `docs/benchmarks/milestone-11.md`.

## Step 5: records

- `docs/benchmarks/milestone-11.md`, `docs/PROGRESS.md`.
- A decision record `parallel-scheduler.md` (the graph kept with keyless nodes, the scheduler's structures, one worker
  at a time at build, the counter's two modes, the constants fixed by step 4, the padding form and the unpadded
  profile), amendments to [worker-threads](../decisions/worker-threads.md) and
  [scheduling](../decisions/scheduling.md) where they differ, and [DECISIONS.md](../DECISIONS.md) lines.
- The padded-against-unpadded verdict in [benchmark-criteria](../decisions/benchmark-criteria.md).
- The milestone's API sketch amended where the code differs.

## Decisions taken by this plan

1. **Runtime first, processor merging it in**: generated code needs `SystemAccess` and the entry points.
2. **The processor computes access; the engine adds values and conflicts.** Excluded components are not access.
3. **`withAccess` chained last on every system**, standalone ones included (their `groupParallel` is `true`).
4. **`EngineConfig`'s new settings are read through `ApiAccess`**, so no public getter is added.
5. **Keyless phase nodes stay in a parallel group's graph** and complete inline: removing them would turn a phase
   boundary of `n` and `m` systems into `n × m` edges.
6. **Worker instances are created one worker at a time** at engine build, each on its own thread, so registration in
   the world is never concurrent.
7. **The change counter is atomic only when workers exist**, so engines without workers keep Milestone 7's cost.
8. **Capacity reserves are limits stored at growth**, so the hot paths of buffers and tables gain no work.
9. **Padding fields are private `unused`-prefixed bytes**, never a suppression.
10. **Both modes of `ecs-tests` through a system property and a tag**, one helper building every injector.
11. **Starting constants** `MIN_CHUNK_ROWS = 1,024` and a spin bound of `2^12` rounds, fixed by step 4.

## Exit

- `./mvnw clean verify` passes from a local repository holding no `be.imgn.ecs` artifact, both `ecs-tests` executions
  included, and `./mvnw -pl ecs -Punpadded package` builds the unpadded jar.
- Every test the milestone lists passes; every processor check has its compile-error test.
- Every allocation test reads exactly 0 bytes on every participant thread.
- Every benchmark meets its threshold, and the non-regression ratios hold.
- An implementation review by a separate agent, its blockers and majors fixed.

## Runtime notes for the processor

Written by step 1 (`m11-runtime`); binding for step 2.

- **Access.** `be.imgn.ecs.spi.SystemAccess(List<String> reads, List<String> writes, boolean declared,
  boolean groupParallel, boolean parallel)` as the contract says, plus `SystemAccess.DEFAULT` (no keys, not declared,
  `groupParallel` true, not parallel). `SystemInfo.withAccess(SystemAccess)` is a copy chained last; `access()` reads
  it. Keys are binary names; never put value annotations in them: the engine adds value access from the
  `ValueUse`s. Every system of one group must carry the same `groupParallel`, or engine build fails.
- **Entry points.** `GeneratedSystem` keeps `run(float)` and gains `newWorkerInstance(EngineContext)`,
  `openNode(float)`, `prepareChunks(GeneratedSystem)` and `run(Table, int, int, Commands)`; the base methods throw
  `UnsupportedOperationException`. `tableCount()` and `table(int)` are new **final** methods: generated code must
  not declare methods of those names (the protected fields `tables` and `tableCount` stay).
- **Who calls what.** With workers, the engine treats a system as `@Parallel` when `access().parallel()` is true:
  - at engine build, each worker calls the primary's `newWorkerInstance` on its own thread, one worker at a time,
    then the engine attaches the instance (`attach`) itself;
  - each tick, the participant that starts the node, the thread that ticks or a worker, calls the primary's
    `openNode(delta)`: the interval check on the primary's accumulator (`false`: no run), `begin()`/`since()` when
    the system calls them, the value reads with their null checks, then `Queries.begin` (windowed for a filtered
    query), all into plain fields;
  - when the node has rows, the same thread calls `prepareChunks(primary)` on every worker instance: copy the node
    fields, then `Queries.begin` on the instance's own queries;
  - the chunk `run(table, from, to, chunkCommands)` runs on any participant: read only node fields, pass
    `chunkCommands` wherever the method takes `Commands`, `Queries.reset` after each call, latest stamps raised in a
    `finally`.
  - The engine calls `Queries.end` on every begun instance's queries itself, at the node's completion or after a
    failure: generated `openNode`/`prepareChunks`/chunk `run` never call `Queries.end`.
- **Worker context.** `context.commands(info)` returns the engine-wide inert buffer's `Commands` (it never records:
  a worker instance's stores, owned by it, refuse writes); `context.query(...)` (both overloads) creates a new query
  and records it for the instance; `context.value(name)`, `componentId`, `storeComponentId`, `stores()` and
  `world()` answer as the engine's context does. The context is closed once `newWorkerInstance` returns.
  `newWorkerInstance` passes this instance's component ids and value slots to the generated constructor.
- **Without workers** nothing changes: the engine never calls the four entry points and runs `run(float)`.

### Deviations of step 1 from the plan

- **Throwables are caught by `FutureTask.runAndReset()`** (internal `Guard`), not by a `catch (Throwable)`: the
  parent's Checkstyle forbids broad catches (`IllegalCatch`), and no suppression is added. The task is reused while
  runs return normally, so nothing allocates; a failing run takes a new task (the failure path may allocate).
- **Wake scan.** The wake rule scans every participant's parked slot, the thread that ticks first, then the workers
  in order. A worker parking inside a tick leaves it first (plan check amendment) and is not woken at the tick's end:
  it waits as a worker between ticks does, so the end of a tick wakes only the thread that ticks, if it parked.
- **`Cursor` is not padded.** It is public API, and the milestone keeps public classes' shape; its per-entity state
  is written only by the participant owning its query, whose `QueryState` (padded) is allocated right before it.
  `FalseSharingBenchmark` decides whether a remedy is needed.
- **Chunk buffers** replace a `@Parallel` system's own buffer in its group's flush order (a `FlushList` rebuilt when
  a new matching table adds buffers). A chunk buffer's value tables double when they overflow during a tick; every
  chunk buffer grows to the system's largest tick volume when its node completes (`ChunkVolume`).
- **SPI additions** beyond the contract, all engine-only: `Table(int, ComponentDescriptor[], int[], int, int)` (a
  reserve of rows never written) and `Table.ensureCapacity(int)`; `StoreSupport.concurrentCounter()`;
  `Schedule.graph(String)` returns a `Schedule.GroupGraph` class (Error Prone rejects array record components).
- **Unpadded build.** `build-helper-maven-plugin` 3.9.0 adds `src/padded/java` by default and `src/unpadded/java`
  under `-Punpadded`, whose build directory is `target/unpadded`; JOL 0.17 at test scope; both versions from the
  root POM's properties.
