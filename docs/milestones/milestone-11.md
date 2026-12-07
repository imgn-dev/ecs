# Milestone 11: Parallelism

## Scope

- **Worker threads from a user `ThreadFactory`**: `EngineConfig.workers(threadFactory)` (count
  `availableProcessors() - 1`, read at engine build) and `EngineConfig.workers(threadFactory, count)`; a count of 0,
  given or computed, behaves exactly like no factory (the factory is never called). Workers are created at engine
  build, platform threads only (a virtual thread fails engine build), stopped by the engine's `@PreDestroy` and
  `Engine.close()`; an engine build that fails after some workers started stops and joins them before rethrowing.
  Without a factory, no thread is created (vision §7.11 "Switching parallelism on", "Workers";
  [worker-threads](../decisions/worker-threads.md)).
- **Group parallelism switch**: a group runs its graph on the workers unless declared
  `@GroupingAnnotation(parallel = false)`; `EngineConfig.parallel(group, boolean)` overrides the declaration (vision
  §7.11, §3.2). Systems of one group that carry different declarations (compiled against different versions of the
  group annotation) fail engine build, naming the group and two of them; `parallel` given a phase fails engine build;
  given an annotation no system uses as its group, it has no effect, like an absent ordering target (§7.9).
- **Declared access and conflicts**: access derived from signatures (component and `Store<C>` parameters write unless
  `@Read`; aspect-only, `@Changed`, `@Added` and `Query` components read; `Commands` never conflicts); resources with
  `@Reads(K.class)` / `@Writes(K.class)`; no-entity systems exclusive unless they declare access; systems of one host
  always conflict; providers write and consumers read a resource keyed by the value annotation, which does not lift a
  provider's exclusivity (vision §7.11 "Access", §7.19 "Visibility"; [scheduling](../decisions/scheduling.md)).
  Using another member's store during a tick (one kept in a host field) is access the user did not declare, outside
  the parallel contract: its `write` throws unless its owner happens to run concurrently in a parallel group, where it
  passes the check and is a documented misuse (*Per-chunk buffers*), and its `read` or `has` may race with the
  component's writers in a parallel group, like any state the engine cannot see (a documented misuse).
- **Conflict edges and the full graph**: one edge from each system to every later system it conflicts with (later in
  the defined order), added to the ordering, phase entry/exit and `@Flush` barrier edges of Milestone 4, then the whole
  graph reduced transitively (vision §7.11 "Between systems: the graph"). Milestone 4 builds that graph only at engine
  build (`Schedule`) and ticks a flat array with flush indices; a parallel group keeps the reduced graph for its ticks,
  its keyless phase entry and exit nodes as empty nodes completed inline, while a sequential group keeps Milestone 4's
  flat array and flush indices.
- **Graph execution on the workers** (vision §7.11 "Running the graph"): predecessor counts in an
  `AtomicIntegerArray` reset each tick from a preallocated `int[]`, a lock-free ready queue sized to the node count,
  empty barrier nodes completed inline, inactive and non-firing interval systems (and `@Parallel` nodes with no rows)
  completed at once, the loop thread taking part; plus what the vision leaves open, specified under *Runtime behaviour*:
  a remaining-node counter that ends the tick, a registry of open chunked nodes, the wake rule, and a join protocol
  under which only workers that took part in a tick must leave it.
- **`@Parallel` per-entity systems**: rows split into chunks fixed per tick, one generated system instance per
  participant (own `$C$$Impl` instances, stores, queries), one command buffer per chunk applied in chunk order, in any
  group, in a sequential group and in a system's own tick; without workers, Milestone 1's `run(delta)` on the loop
  thread with the system's own buffer, sequentially in row order (vision §7.11 "Inside a system", §4.1, §7.3 "During
  a tick"). `@Parallel` combines with `@Flush` (the barrier follows the node's last chunk) and with `@Interval` (one
  accumulator check per node).
- **Hand-off and failures**: a preallocated reusable barrier on volatile/atomic state with spin-then-park; worker
  throwables caught into preallocated slots, the tick stops starting systems, every participant that joined still
  leaves, the first throwable is rethrown on the loop thread with the others suppressed (vision §4.3 "Failures",
  §7.11 "Workers").
- **Flushes on workers**: a `@Flush` node in a parallel group applies buffers and dispatches observers on the
  thread that completes it, which may be a worker; observers still never run concurrently with systems or with each
  other (vision §7.11; cross-milestone rule: "observers run on the loop thread" is not a guarantee).
- **False-sharing measures** (vision §7.11 "False sharing"): every system instance is padded, so it separates the state
  of systems that run concurrently; per-worker instances allocated by each worker on its own thread; all runtime-owned
  state written per entity or per hand-off padded on both sides with `byte` padding fields, whose offsets a unit test
  checks; detection by `FalseSharingBenchmark` against a padded reference after young and full collections, and a remedy
  chosen here if it fails; the padding's own benefit measured by running the benchmarks against an unpadded build of
  `ecs` too.
- **Scaling benchmark** with hardware-neutral speed-up criteria relative to hand-written parallel baselines, and gated
  coordination costs (vision §8.5; [benchmark-criteria](../decisions/benchmark-criteria.md)).

## Non-goals

- Mutating the world from threads other than the loop thread, or ticking one engine from several threads (vision §2).
- Thread affinity, priorities and NUMA placement: the user's `ThreadFactory` controls threads.
- An `Executor`-based mode (rejected in [worker-threads](../decisions/worker-threads.md)).
- Snapshots (Milestone 12); several engines per process and `EngineConfig` filters (Milestone 13).
- Running small parallel groups inline automatically: no switch is built; `smallGroup` bounds the cost of a
  one-system group and `breakEven` reports where splitting starts to pay.
- Padding components: hot-path instances are generated `$C$$Impl` subclasses, which could carry padding fields
  (the vision's remedy), but get none unless `FalseSharingBenchmark` fails.

## Modules

- **`ecs-processor`**: recognizes `@Reads`, `@Writes` and `@Parallel` (by qualified name); emits each system's access
  into its `SystemInfo` constants (Milestone 4's convention); for `@Parallel` systems, emits `openNode`,
  `prepareChunks`, the chunk `run` and `newWorkerInstance`; adds the checks listed under Test requirements, and a
  `NOTE` (never a warning: the parent compiles with `-Werror`) for `@Reads`/`@Writes` on a standalone system.
- **`ecs`**: the annotations; `EngineConfig.workers`, `EngineConfig.parallel`; `Engine.close()`; internal packages
  for access sets, conflict edges and transitive reduction, the parallel scheduler (ready queue, remaining counter,
  chunk registry, join word, parked slots), workers, chunk planning and per-chunk buffers, failure slots, padding
  classes; `GeneratedSystem` gains leading padding; the world's change counter moves to a padded holder.
- **`ecs-tests`**: end-to-end tests with workers, sequential-equivalence tests, failure and lifecycle tests, the
  exact zero-allocation test extended to workers.
- **`ecs-benchmarks`**: `ParallelScalingBenchmark`, `FalseSharingBenchmark`, padded hand-written parallel baselines,
  with unpadded variants.
- POMs: no new runtime dependency (only `java.util.concurrent`). Test scope in `ecs` and `ecs-benchmarks`:
  `org.openjdk.jol:jol-core`, for the field-offset test (not managed by the parent; version from the Versions plugin).
  The JDK exposes field offsets only through `sun.misc.Unsafe.objectFieldOffset`, deprecated for removal, whose
  `removal` warning fails `-Werror` and may not be suppressed; HotSpot's `PrintFieldLayout` exists only in debug
  builds; and no Unsafe-free heuristic (object sizes, timing) proves where a field sits. JOL is the one dependency
  that makes the padding provable, and only tests see it. Approved by the owner at the Phase 2 milestones gate.
- **Unpadded build** (`ecs`, benchmarks only): a Maven profile of `ecs` (`-Punpadded`) that compiles the padding
  classes as field-less versions, so every padded class keeps its name and hierarchy and loses only its padding
  fields (arrays keep their strides, which are part of the data layout, not padding classes); the default build is
  unchanged, the profile changes no parent setting, and its artifact is never installed or published (the plan
  fixes the mechanism: the profile builds into its own output directory, from which the benchmark run takes the
  `ecs` jar). JOL plays no part in it: it is a test dependency, absent from every benchmark run. Neither touches
  user-facing code (owner's condition at the Phase 2 milestones gate): the padding classes are package-private or
  internal, the public API and the generated sources are identical in both builds, and only tests and benchmarks use
  JOL and the profile.

## API sketch

```java
package be.imgn.ecs;

public final class EngineConfig {                 // Milestone 1's value; each method returns a changed copy
    public EngineConfig workers(ThreadFactory threadFactory);             // availableProcessors() - 1, at build
    public EngineConfig workers(ThreadFactory threadFactory, int count);  // IAE if < 0; 0 = no factory
    public EngineConfig parallel(Class<? extends Annotation> group, boolean parallel);
}

@Target(ElementType.METHOD) public @interface Reads { Class<?>[] value(); }   // resource or component keys
@Target(ElementType.METHOD) public @interface Writes { Class<?>[] value(); }  // writing implies reading
@Target(ElementType.METHOD) public @interface Parallel {}                      // per-entity systems only

public interface Engine extends AutoCloseable {
    @Override void close();      // stops and joins the workers; idempotent; ISE inside a tick or from an observer
}
```

`@GroupingAnnotation`'s `boolean parallel() default true`, declared with the shipped groups in Milestone 4, takes
effect here.

Generated and SPI (`be.imgn.ecs.spi`, for generated code only):

```java
public record SystemAccess(List<String> reads, List<String> writes,   // keys by binary name: components and
                           boolean declared,                          // resources; @Reads/@Writes present
                           boolean groupParallel,                     // the group's parallel declaration
                           boolean parallel) {}                       // @Parallel

public final class SystemInfo {   // Milestones 1 to 10, plus:
    public SystemInfo withAccess(SystemAccess access);   // copy, chained last by the contribution
    public SystemAccess access(); // read once at engine build; value access is added by the engine (Milestone 6)
}                                 // default access: no keys, not declared, groupParallel true, parallel false

public abstract class GeneratedSystem {          // extends a package-private class of 128 `byte` padding fields
    public final int tableCount();                // engine-only: the matching tables, for chunk planning
    public final Table table(int index);
    // @Parallel systems only: generated overrides; the base methods throw UnsupportedOperationException
    public GeneratedSystem newWorkerInstance(EngineContext context);    // on the worker's own thread
    public boolean openNode(float delta);         // primary instance, on the starting thread; false: no run
    public void prepareChunks(GeneratedSystem primary);                 // each worker instance, starting thread
    public void run(Table table, int fromRow, int toRow, Commands chunkCommands);   // one chunk
}
```

`newWorkerInstance` calls the generated constructor with a per-participant `EngineContext` that hands out new stores
and queries and the same component ids and value slots; its `commands(MemberInfo)` returns one engine-wide inert
buffer, never flushed and never set recording (any recording call on it throws `IllegalStateException`, Milestone 2),
so worker instances add no buffer to the flush order. With workers, a `@Parallel` system records only into chunk
buffers: the chunk `run` passes the chunk's buffer, and the primary instance's own buffer stays empty. `openNode` runs
the interval check (Milestone 4), calls `begin()` once for the system per tick, never per worker (Milestone 7), and
stores the delta (the amount, for an interval system), the start, `since()` and every value slot read (with its null
check, Milestone 6) into plain fields of the instance. `prepareChunks` copies those fields from the primary instance
into a worker instance. The chunk `run` reads only these fields, and passes `chunkCommands` to the user method
wherever it takes `Commands`. A `@Parallel` system's stores are all `@Read` (a writable `Store<C>` is a compile error,
below), so neither entry point stamps a store, and Milestone 2's write rule holds for per-worker stores as for the
primary's: a worker instance's store has the inert buffer as its owner, so its `write` throws
`IllegalStateException` in a chunk and anywhere else, while `read` and `has` work.

Each participant's instance has its own `Query` parameters, made usable as a system's are (Milestones 3 and 7):
`openNode` begins the primary instance's queries and `prepareChunks` the worker instance's, each with
`Queries.begin(query)`, or for a change-filtered query `Queries.begin(query, since, start)` with the node's window
(the copied fields); the chunk `run` calls `Queries.reset` after each user call; and the node's completion (on the
thread completing it, ordered after every chunk by the finished counter) or the failure path's reset calls
`Queries.end` on the queries of every instance begun for the node. The runtime reaches them without generated help:
the engine records, per instance, the `Query` objects its `EngineContext` handed out at construction (the primary's
through `query(info, ...)`, each worker instance's through its per-participant context), so no SPI method is added.

### Runtime behaviour

- **Participants** are the workers plus the loop thread: `P = count + 1`. The primary instance (from the
  contribution) serves the loop thread; worker `w` uses the instance it created.
- **Tick start**: the clamp check (Milestones 7 and 8) runs first, on the loop thread, after every tick check and before
  anything is published to the workers; then the loop thread resets the predecessor counts, the queue slots (to `-1`),
  the remaining-node counter (to the node count) and the chunk registry, publishes the roots, then opens the tick: it
  advances the epoch in the join word (a volatile `long`: epoch, open bit, joined count), the release that publishes the
  reset state, and applies the wake rule.
- **Finding work**: a participant loops over (1) the chunk registry, a preallocated array with one entry per
  `@Parallel` node of the group, claiming a chunk of any open node by `getAndIncrement` on its chunk counter; (2) the
  ready queue, reading the slot at `head` and advancing `head` by CAS only once that slot is published, so no
  participant ever commits to a slot that will not be published; (3) the remaining counter: at zero, it leaves the
  tick. Otherwise it spins (`Thread.onSpinWait()`, a bounded count, well under 1 ms, fixed by the `coordination`
  benchmark and documented in the plan), then writes the current epoch into its padded parked slot (a `long`: `0`
  when not parked, `-1` between ticks; epochs start at 1), re-checks (1) to (3), and parks.
- **Completion**: a node completes when its run returns, inline (empty barrier node), at once (inactive system,
  non-firing interval system, `openNode` returning `false`, a `@Parallel` node with no rows: zero chunks, after
  `openNode`) or when its last chunk finishes (a per-node finished counter reaching the chunk count). A `@Flush` node
  completed at once still applies its flush (the flush point belongs to the schedule, Milestones 4 and 5).
  Completing decrements its successors' counts, enqueues those reaching zero, and decrements the remaining counter;
  the decrement to zero unparks only the participants parked in this tick (parked slot equal to the current epoch).
- **Wake rule**: publishing `k` ready nodes, or opening a node of `c` chunks (`k = c - 1`), unparks up to `k` parked
  workers, scanning the parked slots in worker order; spinning workers need no wake.
- **Join protocol**: a worker takes part by a CAS on the join word that increments the joined count, and succeeds only
  for the epoch it saw and while the open bit is set; it decrements the count when it leaves. After the remaining
  counter reaches zero, the loop thread spins until the count is zero and clears the open bit by CAS; that acquire,
  paired with each leave's release, makes everything workers wrote visible. A worker woken late finds the epoch moved
  or the bit cleared and goes back to waiting, so a tick never waits for workers that had no work. Between ticks,
  workers wait on the join word: the same bounded spin, then park with the parked slot holding `-1` (between ticks),
  so the end of a tick never unparks them; only the wake rule of a later tick does.
- **Sequential groups and a system's own tick**: the loop thread runs the defined order; for a `@Parallel` node it opens
  a one-node tick with the same protocol (registry holding that node, wake rule, join word), takes chunks itself, and
  closes it before the next node. The clamp check runs once, at the start of the enclosing tick on the loop thread,
  before the first node; a one-node tick does not repeat it. A sequential group without `@Parallel` nodes never wakes a
  worker.
- **Parking and interrupts**: before parking, a worker clears its interrupt status with `Thread.interrupted()`, so an
  interrupted worker still parks instead of spinning; only `close()` stops workers.
- **Chunks**: when a `@Parallel` node starts, the starting thread calls `openNode(delta)` on the primary instance
  (`false`: the node completes at once), then splits the row count `R` of the matching tables (frozen during the
  tick) into row ranges that never cross a table, of `max(MIN_CHUNK_ROWS, ceil(R / (4 * P)))` rows (constants fixed
  by the scaling benchmark and documented in the plan); `R = 0` (no matching table, or only empty ones) gives zero
  chunks and the node completes at once. Otherwise it calls `prepareChunks(primary)` on every worker instance and
  publishes the node in the registry by a volatile write of its chunk counter, which orders all of this before every
  claim. Every chunk raises a table's latest stamp to the same start value, a benign race ordered for readers by the
  node's completion; the chunk `run` raises it in a `finally`, as Milestone 7's loops do, so a chunk that throws after
  stamping rows still covers them.
- **Per-chunk buffers**: each chunk index has its own preallocated `Commands` buffer owned by the node, whatever
  participant claims it; the flush applies them in chunk order, the sequential row order, so results and real handles
  do not depend on which thread ran which chunk. The participant running a chunk sets that buffer's `recording` flag
  (Milestone 2) right before the chunk and clears it right after, also when the chunk throws. A buffer passed to
  another thread while its chunk runs (kept in a host field and used by a concurrent chunk), like a system's buffer or
  writable store kept in a host field and used by another system while both run concurrently in a parallel group,
  passes that check: a documented misuse, a data race with undefined results, which no thread check catches (it would
  cost a `Thread.currentThread()` compare per recording call or write). Capacity depends on the node's total volume
  only, never on which rows a chunk covers: churn moves recording rows between chunks from tick to tick (swap-remove,
  append), so a per-chunk high-water mark would keep rising at random. For each array of the buffers, the node keeps the
  largest total length its chunk buffers used in one tick, updated when the flush applies them; whenever that mark
  rises, every chunk buffer of the node grows to hold it, and a chunk buffer that overflows during a tick grows to the
  larger of its doubled capacity and the mark. Any chunk can thus hold the node's largest tick, and once the node's
  total stops rising no buffer grows, wherever the rows fall. The cost is bounded by (`4P` + matching tables) × that
  largest total per node. A node has at most `4P` chunks plus one per matching table; the chunk bounds and buffers are
  sized at engine build from the current matching tables, and their number grows only when the system's matching table
  count grows (a new table, a structural change), never in steady state.
- **Provisional handles**: Milestone 2's resolution rule applies to chunk buffers, applied in chunk order. Chunks of
  one node, and systems with no edge between them in a parallel group, may run in any order, so a handle created in
  chunk `j` and handed through shared state to chunk `i < j` (or created by a system and used by one whose buffer is
  applied earlier in the defined order) throws `IllegalStateException` at the flush, a failure of the tick; a handle
  handed to a later chunk, or to a later system, resolves. The check is the same one compare per provisional operand.
  Ranges open and fresh ids are taken only when a buffer's range is reset (Milestone 2, scope item 2): at the end of
  a flush or at a discard, on the thread running it with nothing else running, never on a recording thread; chunk
  buffers added for a new matching table get their ids when the table is created, at a flush or between ticks. The
  table mapping buffer ids to buffers is therefore written only there, never concurrently, and read by recording
  threads (the record-time range check of a cross-buffer handle) only after the release that starts the next node or
  tick; it grows by doubling only when a buffer retires its id (every 2^31 creates of that buffer at most), so ticks
  without a fresh id allocate nothing.
- **Flushes**: a `@Flush` node applies the buffers recorded since the last flush (systems in the defined order, each
  `@Parallel` system's chunk buffers in chunk order) and dispatches observers on the thread that completes the node
  (its run, its last chunk, or the participant completing it at once), with nothing else running. In a sequential
  group or a system's own tick, a `@Parallel` + `@Flush` node's flush runs on the loop thread after its one-node tick
  closes. The end-of-tick flush runs on the loop thread.
- **Closed engine**: after `close()`, `SystemGroup.tick` and `SystemHandle.tick` throw `IllegalStateException`,
  checked after the delta check and before Milestone 5's tick-running check (the order becomes delta, closed, tick
  running, observer, open cursor); `activate()`/`deactivate()` of system and host handles throw it too. The world stays
  usable and observers keep dispatching after `close()` (between-ticks `World` and `Store` calls, the `world.commands()`
  flush); recording `commands.activate`/`deactivate` into any buffer (`world.commands()` or an observer's) then throws
  `IllegalStateException` at record time. `close()` is legal while a `world.commands()` cursor is open: toggles recorded
  before it still apply at the last cursor close (they only set flags, and no tick runs them).
- **Failure**: the failing participant stores its throwable in its padded slot, sets the volatile failed flag and
  unparks the participants parked in this tick; participants check the flag before taking a node or chunk, so none
  starts; each leaves once its running node or chunk finishes, without waiting for the remaining counter; once the
  joined count is zero, the loop thread discards the buffers recorded since the last flush, resets the tick state,
  advances the counter once (Milestone 7's failed-tick advance) and rethrows. The first failure is the first one
  recorded: each failing participant CASes its participant index into a padded `first` word (initially `-1`) before
  setting the flag; that throwable is rethrown, the others are added as suppressed in participant order. The failure
  path may allocate (suppressed exceptions).
- **Padding**: HotSpot lays out superclass fields first, but fills gaps (the 4 bytes after a 12-byte header, alignment
  holes) with subclass fields that fit, so a superclass of `long` padding leaves subclass `int`, `boolean` and
  compressed reference fields at offset 12, before the padding (checked on JDK 25). Padding is therefore made of `byte`
  fields, which start right after the header and leave no gap. `GeneratedSystem` starts with 128 `byte` padding fields,
  so every system instance separates the objects allocated after it (its `$C$$Impl` instances, stores and queries,
  created by its constructor) from those of the system allocated before; per-worker instances add allocation on the
  worker's own thread. Runtime objects written per entity or per hand-off are padded on both sides through their class
  hierarchy: a padding superclass of 128 `byte` fields, the hot fields, and a padding subclass of 144 `byte` fields
  (some of its bytes fill holes among the hot fields). They are: `Commands` cursors and `recording` flags and the
  `Query` in-use bitmask (held in padded internal objects, so the public classes keep their shape), parked slots,
  failure slots and the `first` word, each node's chunk and finished counters, the queue's `head` and `tail`, the join
  word with the failed flag, and the world's change counter (advanced at every system start, flush and observer batch,
  `begin()` and `end()`, on workers too, and at the end of every tick, completed or failed). A unit test checks the
  result, not the scheme: for every padded class, each field declared below the padding superclass lies at least 128
  bytes from the object's start and from its end (instance size), and for `GeneratedSystem` and a generated system
  class, every field of theirs lies at least 128 bytes from the start; under the default header and under
  `-XX:+UseCompactObjectHeaders`. Array-backed per-participant slots use strides of 32 `int`s or 16 `long`s, slot `i` at
  `(i + 1) × stride`, with one extra stride at the end, so no slot shares a line with the array header or with the
  object after the array. Every array of a per-chunk buffer keeps its last 128 bytes unwritten (capacity checks stop
  short of them), so buffers of chunks run at the same time never share a written line, wherever a collector places
  them.

### As built

Where the code differs from the sketch above ([plan](../plans/milestone-11.md), its runtime notes and deviations;
[parallel-scheduler](../decisions/parallel-scheduler.md)):

- `SystemAccess(reads, writes, declared, groupParallel, parallel)` with `SystemAccess.DEFAULT`, chained last on every
  system through `withAccess`; `GeneratedSystem` gains final `tableCount()`/`table(int)` and the four entry points
  `newWorkerInstance`, `openNode`, `prepareChunks` and the chunk `run`.
- Engine-only SPI additions: a `Table` constructor with a row reserve, `Table.ensureCapacity`,
  `StoreSupport.concurrentCounter()`, and `Schedule.graph` returning a `GroupGraph`.
- Throwables on workers are caught through a reused `FutureTask` (Checkstyle forbids broad catches); per-participant
  step state and guard tasks are padded; `Cursor`, public API, is not.
- `@Parallel` on a no-entity system or a provider is an error; `@Reads`/`@Writes` on a standalone system gets a note.
- `ecs-tests` runs twice, the second time with three workers (`ecs.tests.workers=3`), excluding tests tagged
  `loop-thread`.
- **Benchmarks:** 190 of 194 gates met; the `parallelLight` field speed-up, a Parallel-collector false-sharing cell
  and the padded/unpadded ratio have thresholds set from the measurement, and the padding stays
  ([results](../benchmarks/milestone-11-13.md), [report](../benchmarks/milestone-11-report.md),
  [criteria](../decisions/benchmark-criteria.md)).

## Usage examples

Switching parallelism on (the user accepts the contract by providing the factory):

```java
var threads = Thread.ofPlatform().name("ecs-worker-", 0).daemon(true).factory();
try (var injector = Injector.builder()
        .bind(EngineConfig.class, EngineConfig.defaults().workers(threads))
        .build()) {
    var engine = injector.getInstance(Engine.class);
    var update = engine.systems(Update.class);          // parallel: @Update is not declared parallel = false
    var render = engine.systems(Render.class);          // sequential on the loop thread
    while (running) {
        update.tick(updateDelta);
        render.tick(renderDelta);
    }
}   // @PreDestroy stops the workers
```

Independent systems run concurrently, derived from their signatures:

```java
public final class Movement {
    @Update
    void move(Position position, @Read Velocity velocity, @Delta float delta) { ... }   // writes Position
}

public final class Aging {
    @Update
    void age(Health health, @Delta float delta) { ... }   // writes Health: no conflict with move, may overlap it
}

public final class Combat {
    @Update
    @After(Movement.class)
    void collide(@Read Position position, @Read Hitbox hitbox, @EntityId long entity,
                 @ActiveEnemy Query enemies, @Read Store<Position> positions, Store<Health> healths) { ... }
    // reads Position, writes Health: conflict edges after move and after age
}
```

Resources for state the engine cannot see, and a no-entity system that is not exclusive:

```java
public final class Scoring {
    private final ScoreBoard board;

    @Inject
    public Scoring(ScoreBoard board) { this.board = board; }

    @Update
    @Writes(ScoreBoard.class)
    void score(@Read Health health, @EntityId long entity) { board.recordAlive(entity); }
}

public final class ScorePublishing {           // another host: only the declarations relate it to Scoring
    private final ScoreBoard board;

    @Inject
    public ScorePublishing(ScoreBoard board) { this.board = board; }

    @Update
    @After(Scoring.class)                      // the order; without it the tie-break puts publish first
    @Reads(ScoreBoard.class)                   // declared access: no longer exclusive; the write/read conflict
    void publish() { board.publishTotal(); }   // stops it from overlapping score; may overlap any system that
}                                              // does not write ScoreBoard and is not ordered before it
```

A conflict never reorders systems: its edge follows the defined order (vision §7.9, §7.11), whose tie-break is the
host binary name, and `…ScorePublishing` sorts before `…Scoring`. The `@After` constraint is what places `publish`
after `score`; the conflict only stops the two from overlapping. On this page, `score` reads `Health`, which `age`,
`collide` and `bleed` write (all sorting before `Scoring`), and `move` precedes `collide`, so every other `@Update`
system here finishes before `score` starts, and `publish` overlaps none of them.

A system split across the workers, recording into its chunk's buffer:

```java
public final class Bleeding {            // thread-safe for this method: no host state is written
    @Update
    @Parallel
    void bleed(Health health, @EntityId long entity, Commands commands) {
        health.points--;
        if (health.points <= 0) {
            commands.destroy(entity);    // applied at the flush, in chunk order: same result as sequential
        }
    }
}
```

Overriding a group's declaration:

```java
var config = EngineConfig.defaults()
        .workers(threads, 3)
        .parallel(Render.class, true)    // shipped @Render runs its graph on the workers
        .parallel(Update.class, false);  // @Update stays on the loop thread; its @Parallel systems still split
```

Failures surface on the loop thread:

```java
try {
    update.tick(delta);
} catch (IllegalStateException e) {      // thrown by a system on some worker: same instance, others suppressed
    log.error("tick failed", e);         // commands recorded since the last flush were discarded
}
```

## Dependencies

- **Milestone 1**: `EngineConfig`, engine build, generated system classes, `GeneratedSystem`, `$Host$$Systems`, JMH
  harness rules, baselines and the exact zero-allocation test.
- **Milestone 2**: `Commands` buffers and their flush order, provisional handles, `Store<C>`, failure semantics with
  buffers discarded, `@Flush`, the buffers' `recording` flag.
- **Milestone 3**: aspects (aspect-only reads), `Query` parameters and per-instance cursor pools (one per participant)
  and their in-use bitmask.
- **Milestone 4**: no-entity and interval systems, the defined order, ordering and phase edges, entry/exit and
  barrier nodes, `SystemInfo` metadata, `@GroupingAnnotation(parallel = ...)` on the shipped groups.
- **Milestone 5**: activation flags read by the scheduler, a system's own tick (a `@Parallel` standalone system runs
  on the workers), `commands.activate`/`deactivate`.
- **Milestone 6**: value slots (fields of the `@Singleton` value descriptors) and provider/consumer edges (the value
  resource keys), the per-run null check.
- **Milestone 7**: the change counter (made atomic here once workers exist) and its failed-tick advance,
  `begin()`/`since()` called once per system per tick, latest stamps raised once per table in a `finally` (here once
  per chunk).
- **Milestone 8**: observers dispatched at flushes, including a `@Flush` barrier released on a worker; the observer
  guard (`tick`, `close()` from an observer).
- **Milestone 9**: `RelationStore<C>` access (a writable one is rejected on `@Parallel`); cascades at flushes.
- **Milestone 10**: `commands.spawn` in per-chunk buffers.

## Prerequisites from gaia and inject

Relied on, all present in the published inject 0.2.0: `@PreDestroy` on the `@Singleton` engine, invoked by
`Injector.close()`; `Injector.builder().bind(EngineConfig.class, ...)` replacing the `@Default` binding. gaia-processing
0.2.0 for the new checks and the `NOTE` diagnostic. Missing: none.

## Test requirements

**Processor tests** (gaia-processing-testing), each a compile error on the offending element unless noted:

- `@Parallel` on a no-entity system, a provider, an observer or a non-system method.
- `@Parallel` with a writable `Store<C>` or `RelationStore<C>` parameter.
- `@Parallel` with `@Read Store<C>` or `@Read RelationStore<C>` where the system writes `C` (writable parameter or
  `@Writes(C.class)`).
- `@Reads`/`@Writes` on an observer or a non-system method; a primitive, array or `void` key; the same key in both.
- `@Reads`/`@Writes` on a standalone system: a `NOTE` ("no effect on a standalone system"), no error, no warning.
- `@Parallel` with `@Flush`, with `@Interval`, and on a standalone system: accepted.
- Generated-source tests: access constants in `SystemInfo` for every parameter kind and annotation, the group's
  declaration, `openNode`, `prepareChunks`, the chunk `run` and `newWorkerInstance` only for `@Parallel` systems, no
  raw or unchecked code under `-Xlint:all -Werror`; for a `@Parallel` system with a plain and a change-filtered
  `Query` parameter, `openNode` and `prepareChunks` begin them (the windowed `Queries.begin` for the filtered one)
  and the chunk `run` calls `Queries.reset` after each user call; for a `@Parallel` system writing a tracked
  component, the chunk `run` raises its tables' latest stamps in a `finally`.

**Runtime unit tests** (`ecs`):

- conflict rules (write/write, read/write, read/read none, same host, exclusive no-entity system, provider
  exclusivity kept by its implicit value access, `@Reads({})` lifting exclusivity); conflict edges follow the defined
  order; transitive reduction against a brute-force closure on random DAGs of up to 64 nodes;
- **liveness** with simulated nodes: random graphs mixing inline barrier nodes, inactive nodes, non-firing interval
  nodes, several `@Parallel` nodes open at once, `@Parallel` nodes with zero chunks and random durations, for P from 1
  to 8, over 100,000 ticks with and without 1 ms gaps between ticks: every tick returns, every node completes once, the
  joined count is zero after each tick, and a worker woken after the tick closed touches no tick state;
- the wake rule (number of unparks per published unit) and a sequential group without `@Parallel` nodes unparking no
  worker; the end of a tick unparks no worker parked between ticks (counted unparks over 1,000 ticks with 1 ms gaps
  and one-node graphs: none at tick end); an interrupted worker still parks (its CPU time stays below 50 ms over 1 s
  of idle ticks);
- chunk planning (boundaries never cross tables, cover every row once, fixed for a given `R` and `P`; `R = 0`, with
  no matching table and with only empty ones, gives zero chunks, calls `openNode` once and `prepareChunks` never, and
  the node completes at once); per-chunk buffers: after warm-up, driving every chunk of a node from one participant
  allocates nothing, also under a churn that keeps the node's total volume constant while shifting the recording
  rows from the first chunks to the last ones and back every tick; chunk arrays grow in number only when the matching
  table count grows; a chunk buffer records only while its chunk runs (ISE before and after, also after the chunk
  threw); a per-worker store reads and answers `has` in a chunk, and its `write` throws ISE there and after the node;
  `Queries.end` called on every begun instance's queries (those its context handed out, the primary's and
  each worker instance's) at the node's completion and after a chunk threw;
- padding layout (JOL, test scope): the field-offset check described under *Padding*, for every padded runtime class
  and `GeneratedSystem`, in this JVM (default header) and in a child JVM started with
  `-XX:+UseCompactObjectHeaders`;
- worker count: `workers(f, 0)` and a computed count of 0 never call the factory; `availableProcessors()` is read at
  engine build; a negative count throws;
- failed engine build: a virtual thread, `null` or a started thread from the factory at its first and at a later
  call, and `newWorkerInstance` throwing on a worker, each fail engine build with a clear message and leave no live
  worker (all started workers joined);
- group declarations: disagreeing `parallel` declarations in one group fail engine build naming the group;
  `EngineConfig.parallel` with a phase fails; with an annotation no system uses, no effect.

**End-to-end tests** (`ecs-tests`), with 3 workers unless stated:

- *Concurrency observed*: two independent heavy systems overlap in time (each records start/end nanos); conflicting
  systems never overlap (an `AtomicInteger` per key asserts mutual exclusion over 10,000 ticks).
- *Sequential equivalence*: a scene of 24 systems over 8 components, with `@Parallel` systems (one using a `Query`),
  interval systems, commands (create, destroy, add, remove, spawn, activate), provided values, `@Changed` systems,
  a relationship with `DESTROY_SOURCE` cascades, observers and a `@Flush`, yields after 500 ticks with 0, 1, 3 and
  7 workers the same world (every component value, every handle, compared through stores) and, per tick, the same
  set of entities seen by each `@Changed` system (stamp values are not compared: concurrent starts take counter
  values in a different order).
- *Group switch*: `@Render` systems run on the loop thread; with `parallel(Render.class, true)` they may run
  elsewhere; `parallel(Update.class, false)` keeps `@Update` on the loop thread while a `@Parallel` system in it still
  uses the workers.
- *Without a factory*: after engine build and 100 ticks, no live thread other than the test thread has a frame of a
  `be.imgn.ecs` class; a `@Parallel` system matching several tables runs through `run(delta)` on the loop thread,
  sequentially in row order, recording into its own buffer.
- *`@Parallel` with `@Flush`*: in a parallel group and in a sequential one, the flush applies every chunk buffer in
  chunk order after the node's last chunk and before any later system starts (a later system sees the created
  entities); in the sequential group the observers it dispatches run on the loop thread.
- *Provisional handles across chunks*: a `@Parallel` system over two tables (at least two chunks, one worker or
  more) passes a handle between two chunks of the node through a shared concurrent hand-off, the receiving chunk
  waiting for it with a timeout; in an earlier tick, chunk `j`'s buffer created entities, so the slot a stale read
  would take holds a live entity's real handle: created in chunk `j` and used in chunk `i < j`, the flush throws
  `IllegalStateException` (the tick fails as under *Failures*) and that live entity is untouched; created in chunk `i`
  and used in chunk `j`, the operation reaches the created entity. Likewise two systems with no edge in a parallel
  group, passing a handle through an injected service: one created by the system later in the defined order and used
  by the earlier one throws, the same stale-slot entity untouched; the reverse resolves.
- *Empty `@Parallel` node*: a `@Parallel` system with no matching rows (no table, then emptied tables) in a parallel
  group and in a sequential one: every tick returns, its successors run in the same tick; when it carries `@Flush`,
  its flush still applies the buffers of earlier systems, as does an inactive or non-firing `@Flush` node.
- *Observers on workers*: an observer dispatched at a `@Flush` of a parallel group records its thread, and over 1,000
  ticks runs at least once on a worker, never concurrently with a system or another observer.
- *Failures*: a system throwing on a worker, a chunk throwing, two systems throwing in one tick (the first recorded
  rethrown, the other suppressed; since the two fail concurrently, the test accepts either as the one rethrown; a
  successor of a failing system never starts), an `Error`, an observer throwing during a `@Flush` released on a worker;
  each tick returns within 1 s, discards the buffers since the last flush, and the next tick runs normally; repeated
  over 1,000 ticks with a failure every 10th. Milestone 7's failed-tick case run on a worker (the throwing
  `@Added(Health.class)` system, then `@Changed(Position.class)`, in a parallel group): the change made between ticks
  is seen exactly once on the next tick; a `@Parallel` writer of `Position` whose chunk throws after changing some
  rows: a `@Changed(Position.class)` reader ticked afterwards does not skip the table and sees exactly those rows.
- *Inactive and non-firing*: inactive systems and non-firing interval systems (`@Parallel` ones included) in a
  parallel group release their successors in the same tick.
- *Lifecycle*: `injector.close()` and `Engine.close()` terminate every worker (joined), `close()` twice is a no-op,
  `close()` and `tick` from inside a tick or an observer throw `IllegalStateException`; after `close()`,
  `SystemGroup.tick`, `SystemHandle.tick`, `activate()`/`deactivate()` of system and host handles and
  `commands.activate`/`deactivate` recorded into `world.commands()` and into an observer's buffer (an observer fired
  by a `World` call after `close()`, which still dispatches) throw `IllegalStateException` at record time; a toggle
  recorded into `world.commands()` before a `close()` made with its cursor open applies at the last cursor close (the
  handle's `isActive()` changes, no worker is started); Milestone 5's check-order test extended: after
  `close()`, a bad delta still throws `IllegalArgumentException`, and a good one `IllegalStateException` (closed)
  even with a cursor open.
- *Visibility*: a provider on one worker and its consumer on another; values provided in one tick read in the next.
- *Handles*: a `@Parallel` standalone system ticked through its handle uses the workers; activation toggled through
  commands in a parallel group applies at the flush.

**Exact zero-allocation test** extended: engine with 3 workers created by a recording `ThreadFactory`; a parallel
`@Update` with independent systems, a `@Parallel` system recording create/destroy churn through its chunk buffers (a
constant number of creates and destroys per tick, whose recording rows move between chunks as rows are swap-removed
and appended), a `Query` used inside a `@Parallel` system, a provided value, a `@Changed` system and a `@Flush` with
an observer; plus a sequential `@Render` holding a `@Parallel` system. After 20,000 warm-up ticks, the allocated bytes
of the loop thread and of each worker (`com.sun.management.ThreadMXBean.getThreadAllocatedBytes`) over 2,000 ticks sum
to exactly zero; every tenth tick is preceded by a 2 ms busy-wait, so workers park and wake.

## Acceptance criteria

### Functional

- Every test above passes under `./mvnw verify`, with the parent's checks (Error Prone, NullAway, Checkstyle).
- The end-to-end suites of Milestones 1 to 10 also pass with 3 workers configured (they run in both modes). Their
  fixtures follow the contract parallel groups impose on state the engine cannot see (vision §7.11 "Access"): this
  milestone adds `@Writes(K.class)` to every fixture system that shares a test recorder `K` (a list, a counter in an
  injected service) with a system of another host, which restores the defined order between them; no assertion
  changes. Tests whose subject is the loop thread itself run without workers only: Milestone 1's exact
  zero-allocation test (extended above) and any assertion that a system or an observer runs on the loop thread.

### Performance

Milestone 1's harness rules apply unchanged (forks, iterations, heap, JDK, ratio errors and the rerun rule), with
throughput mode unless stated. Notation: `e(P)` and `b(P)` are the engine and baseline scores with
`P` participants; `P = 1` is the engine without a `ThreadFactory` and the baseline's sequential loop. Ratio
`r(P) = e(P) / b(P)`; speed-ups `S_e(P) = e(P) / e(1)` and `S_b(P) = b(P) / b(1)`; the speed-up gate
`S_e(P) / S_b(P)` has the relative error √Σ(eᵢ/sᵢ)² over its four scores, and the rerun rule applies to it.

**Gated participant counts**: P takes 1, 2, 4 and 8, plus the default worker count + 1 (reported only). Gates apply
to every P not above C, the number of performance cores of Milestone 1's gating machine, read on the host
(`sysctl -n hw.perflevel0.physicalcpu` on macOS; the physical core count on a machine without core types) and
stated in the report with the JVM's `availableProcessors()`. Absolute `S_e(P)` and `S_b(P)` are reported for every P.

**Baselines**: one per component shape (accessors, fields), each library shape gated against its own, as in
Milestone 1. Every hand-written parallel baseline runs P platform threads synchronized by a hand-written
spin-then-park barrier, with the engine's chunk sizes, and pads each thread's per-entity instances and bookkeeping
with the engine's scheme: the baseline's own instance classes of each shape (benchmark classes, not user components:
each shape's per-entity view of the columns) extend a padding superclass of 128 `byte` fields and
are instantiated through a padding subclass of 144 `byte` fields. An `ecs-benchmarks` unit test applies the
field-offset check of *Padding* to these classes, so the baseline is free of false sharing under any collector by
construction. The idiomatic hand-written parallel SoA loop is reported for each workload. The workloads whose subject
is the per-entity loop (`parallelHeavy`, `parallelLight`, `breakEven` and `FalseSharingBenchmark`) run in both
shapes; those whose subject is scheduling (`independentSystems`, `chains`, `smallGroup`) run in the accessor shape.

`ParallelScalingBenchmark` workloads, each gated at every gated P by `r(P) ≥ 0.90` and `S_e(P) ≥ 0.90 × S_b(P)`
unless stated:

- `parallelHeavy`, 1M and 100k entities: one `@Parallel` system `simulate(Particle, @Read Field, @Delta float)`
  doing 16 dependent multiply-add steps per entity.
- `parallelLight`, 1M entities: one `@Parallel` `move(Position, @Read Velocity, @Delta float)` (in the accessor shape
  `position.x(position.x() + velocity.dx() * delta)`, in the field shape `position.x += velocity.dx * delta`),
  memory-bound: `r(P) ≥ 0.85` and `S_e(P) ≥ 0.85 × S_b(P)`.
- `independentSystems`, 100k entities in one table holding `C0..C15`: 16 hosts with one `@Update` system each,
  writing its own component with the heavy body. Baseline: system `i` runs on thread `i mod P`, then the barrier.
- `chains`, 100k entities: 16 systems in 16 hosts forming 4 independent chains of 4 systems writing one component
  per chain, heavy body (ideal speed-up 4). Baseline: chain `c` on thread `c mod P`, its systems in order. Also
  `S_e(P) ≥ 0.95 × S_e(4)` for gated P above 4 (idle workers cost nothing measurable).
- `coordination`, no entity: 8 hosts, each with one no-op no-entity system declaring `@Reads({})`, so no edges. No
  hand-written baseline: it measures the library's fixed cost, gated in absolute terms on the gating machine.
  `backToBack` (ticks in a row, workers spinning): ≤ 5 µs per tick at P = 4 and ≤ 8 µs at P = 8. `afterGap`
  (`Mode.SampleTime`; `@Setup(Level.Invocation)` busy-waits 1 ms, so workers park): mean ≤ 30 µs at P = 4 and
  ≤ 60 µs at P = 8, p99 reported. Gated at P = 8 only if 8 ≤ C.
- `smallGroup`: Milestone 1's `move` alone in a group at 10k entities, with workers configured at P = 4 and 8, against
  the same engine without workers: ratio ≥ 0.90 (the price every group pays once workers exist).
- `breakEven`: `parallelLight` at 1k, 10k and 100k entities: reported, the smallest count where `S_e(4) > 1`.

**Sequential paths unchanged**: with no `ThreadFactory`, Milestone 1's per-entity iteration benchmark and every
earlier milestone's benchmark still meet their own thresholds, and Milestone 1's per-entity iteration benchmark passes
Milestone 1's non-regression rule against the build before this milestone.

**`FalseSharingBenchmark`**: workloads `parallelLight` at 1M entities and `independentLight` (`independentSystems` with
a light body: one member write per entity), at every gated P from 4, in both shapes: a field-shape write is a store into
the system's `$C$$Impl` instance, which also holds the row, while an accessor-shape write goes to the column and the
instance stores only `$row`, so the two expose false sharing differently. Variants: `asBuilt` (engine built and entities
created in `@Setup(Level.Trial)`, no forced collection), `afterYoungGcs` (`@Setup(Level.Iteration)` allocates
short-lived garbage until the young collector's `GarbageCollectorMXBean` count rose by at least 3, failing otherwise)
and `afterFullGc` (three `System.gc()` calls in `@Setup(Level.Iteration)`); each forked with G1 and with
`-XX:+UseParallelGC`. Gate, for every variant, collector and P: `r(P) ≥ 0.85` against the padded baseline in the same
variant. If it fails, this milestone adopts one of the vision's remedies (re-allocating per-worker state on its worker
after a collection, or padding fields in the generated `$C$$Impl` classes), records the choice in a decision record, and
the gate must then pass.

**Padded against unpadded** (owner's request at the Phase 2 milestones gate): `FalseSharingBenchmark` and
`ParallelScalingBenchmark` also run against the unpadded build, by Milestone 1's non-regression protocol (both builds in
one session on the gating machine, forks alternating, three each), for every workload, variant, collector and gated P.
Gate: padded / unpadded ≥ 0.95 everywhere (the padding never costs beyond noise). Reported: the ratio with its error
for each cell, and the same ratio for the hand-written baselines with and without their padding (run in one JMH session,
as `@Param padded` variants), which shows whether the workload exposes false sharing on that machine at all. If no cell
shows a gain above the noise rule's 5 %, the padding still stays (its cost is at most 272 bytes per padded object and
nothing per entity) and the numbers are recorded in [benchmark-criteria](../decisions/benchmark-criteria.md): the owner
delegated this decision on 2026-12-07.

**Allocation**: exact per-thread counts (`com.sun.management.ThreadMXBean.getThreadAllocatedBytes`), as Milestone 1's
allocation tests count them, on every participant thread (the benchmark thread and each worker): zero bytes over N
ticks after warm-up for every workload, shape and P (for `FalseSharingBenchmark`, the `asBuilt` variant: the others
allocate in their setup on purpose), and the exact zero-allocation test above.
