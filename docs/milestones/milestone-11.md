# Milestone 11: Parallelism

## Scope

- **Worker threads from a user `ThreadFactory`**: `EngineConfig.workers(threadFactory)` (count
  `availableProcessors() - 1`) and `EngineConfig.workers(threadFactory, count)`; workers created at engine build,
  platform threads only (a virtual thread fails engine build), stopped by the engine's `@PreDestroy` and
  `Engine.close()`; without a factory, no thread is created (vision §7.11 "Switching parallelism on", "Workers";
  [worker-threads](../decisions/worker-threads.md)).
- **Group parallelism switch**: a group runs its graph on the workers unless declared
  `@GroupingAnnotation(parallel = false)`; `EngineConfig.parallel(group, boolean)` overrides the declaration (vision
  §7.11, §3.2).
- **Declared access and conflicts**: access derived from signatures (component and `Store<C>` parameters write unless
  `@Read`; aspect-only, `@Changed`, `@Added` and `Query` components read; `Commands` never conflicts); resources with
  `@Reads(K.class)` / `@Writes(K.class)`; no-entity systems exclusive unless they declare access; systems of one host
  always conflict; providers write and consumers read a resource keyed by the value annotation, which does not lift a
  provider's exclusivity (vision §7.11 "Access", §7.19 "Visibility"; [scheduling](../decisions/scheduling.md)).
- **Conflict edges and the full graph**: one edge from each system to every later system it conflicts with (later in
  the defined order), added to the ordering, phase entry/exit and `@Flush` barrier edges of Milestone 4, then the whole
  graph reduced transitively (vision §7.11 "Between systems: the graph").
- **Graph execution on the workers**: predecessor counts in an `AtomicIntegerArray` reset each tick from a
  preallocated `int[]`, a lock-free ready queue sized to the node count, empty barrier nodes completed inline,
  inactive and non-firing interval systems completed at once, the loop thread taking part (vision §7.11 "Running the
  graph").
- **`@Parallel` per-entity systems**: rows split into chunks fixed per tick, one generated system instance per
  participant thread (own flyweights, stores, queries, command buffer), command buffers applied in chunk order, in any
  group and in a system's own tick; one chunk on the loop thread without workers (vision §7.11 "Inside a system",
  §4.1, §7.3 "During a tick").
- **Hand-off and failures**: a preallocated reusable barrier on volatile/atomic state with spin-then-park; worker
  throwables caught into preallocated slots, the tick stops starting systems, every participant still arrives, the
  first throwable is rethrown on the loop thread with the others suppressed (vision §4.3 "Failures", §7.11
  "Workers").
- **False-sharing measures**: per-worker state allocated by each worker on its own thread at engine build;
  runtime-owned per-worker bookkeeping padded to 128 bytes; detection by the false-sharing benchmark, and a remedy
  chosen here if it fails (vision §7.11 "False sharing").
- **Scaling benchmark** with speed-up criteria per participant count (vision §8.5;
  [benchmark-criteria](../decisions/benchmark-criteria.md)).

## Non-goals

- Mutating the world from threads other than the loop thread, or ticking one engine from several threads (vision §2).
- Thread affinity, priorities and NUMA placement: the user's `ThreadFactory` controls threads.
- An `Executor`-based mode (rejected in [worker-threads](../decisions/worker-threads.md)).
- Snapshots (Milestone 12); several engines per process and `EngineConfig` filters (Milestone 13).
- Running tiny parallel groups inline when coordination costs more than the work: the benchmarks report the
  break-even point; no automatic switch is built.

## Modules

- **`ecs-processor`**: recognizes `@Reads`, `@Writes` and `@Parallel` (by qualified name); emits each system's
  access as constants (component binary names read/written, resource keys by binary name, whether access is
  declared, the group's `parallel` declaration); for `@Parallel` systems, emits `run(Table, int, int)` and the
  per-worker instance factory; adds the checks listed under Test requirements.
- **`ecs`**: the annotations; `EngineConfig.workers`, `EngineConfig.parallel`; internal packages for access sets,
  conflict edges and transitive reduction, the parallel scheduler, workers and the hand-off barrier, chunk planning,
  per-chunk command segments, failure slots; `Engine.close()` and `@PreDestroy` stop workers.
- **`ecs-tests`**: end-to-end tests with workers, sequential-equivalence and determinism tests, failure tests, the
  exact zero-allocation test extended to workers.
- **`ecs-benchmarks`**: `ParallelScalingBenchmark`, `FalseSharingBenchmark`, hand-written parallel baselines.
- POMs: no new dependency (only `java.util.concurrent`).

## API sketch

```java
package be.imgn.ecs;

public final class EngineConfig {                 // Milestone 1's value; each method returns a changed copy
    public EngineConfig workers(ThreadFactory threadFactory);             // availableProcessors() - 1 workers
    public EngineConfig workers(ThreadFactory threadFactory, int count);  // count >= 0; 0 means no worker
    public EngineConfig parallel(Class<? extends Annotation> group, boolean parallel);
}

@Target(ElementType.METHOD) public @interface Reads { Class<?>[] value(); }   // resource or component keys
@Target(ElementType.METHOD) public @interface Writes { Class<?>[] value(); }  // writing implies reading
@Target(ElementType.METHOD) public @interface Parallel {}                      // per-entity systems only

public interface Engine extends AutoCloseable {
    @Override void close();                       // stops and joins the workers; idempotent; throws inside a tick
}
```

`@GroupingAnnotation`'s `boolean parallel() default true`, declared with the shipped groups in Milestone 4, takes
effect here. `EngineConfig.parallel` given a phase annotation fails engine build.

Generated and SPI (`be.imgn.ecs.spi`, for generated code only):

```java
public abstract class GeneratedSystem {
    // added: access, read once at engine build (component and resource keys by binary name, whether access is
    // declared, the group's parallel declaration)
    public abstract SystemAccess access();
    // added for @Parallel systems
    public void run(Table table, int fromRow, int toRow);               // one chunk, no accumulator check
    public GeneratedSystem newWorkerInstance(WorkerContext worker);     // called on the worker's own thread
}
```

### Runtime behaviour

- **Participants** are the workers plus the loop thread: `P = count + 1`.
- **Tick hand-off**: the loop thread resets the predecessor counts, publishes the roots, then advances a volatile tick
  epoch and unparks parked workers; workers wait on the epoch (spin with `Thread.onSpinWait()`, then
  `LockSupport.park`). The tick ends when every node has completed and every worker has arrived on its padded arrival
  slot; the loop thread then applies the remaining buffers. Interrupts are ignored; only `close()` stops workers.
- **Chunks**: when a `@Parallel` node starts, the row count `R` of its matching tables (frozen during the tick) is
  split into row ranges that never cross a table, of `max(MIN_CHUNK_ROWS, ceil(R / (4 * P)))` rows; the constants are
  fixed by the scaling benchmark and documented in the plan. Any participant waiting for work claims chunks through
  an atomic counter; the last chunk to finish completes the node. Each chunk records its commands as a segment of the
  claiming worker's buffer, indexed by chunk number, so the flush applies segments in chunk order, which is the
  sequential row order: results and real handles do not depend on which thread ran which chunk.
- **Interval and value reads** happen once per node, on the thread that starts it, before chunking. Every chunk
  raises a table's latest stamp to the same start value, a benign race ordered for readers by the node's completion.
- **Flushes**: a `@Flush` barrier applies the buffers, and dispatches observers, on the thread that releases it,
  with nothing else running; the end-of-tick flush runs on the loop thread.
- **Failure**: the failing participant stores its throwable in its padded slot, sets a volatile failed flag and
  unparks all workers; no new node or chunk starts; running ones finish; every participant arrives; the loop thread
  discards the buffers recorded since the last flush, resets the tick state and rethrows. The failure path may
  allocate (suppressed exceptions).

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

    @Update
    @Writes(ScoreBoard.class)
    void score(@Read Health health, @EntityId long entity) { board.recordAlive(entity); }

    @Update
    @Reads(ScoreBoard.class)                 // declared access: no longer exclusive
    void publish() { board.publishTotal(); }
}
```

A system split across the workers, recording into its per-worker buffer:

```java
public final class Decay {               // thread-safe for this method: no host state is written
    @Update
    @Parallel
    void decay(Health health, @EntityId long entity, Commands commands) {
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

- **Milestone 1**: `EngineConfig`, engine build, generated system classes, `$Host$$Systems`, JMH harness, baselines and
  the exact zero-allocation test.
- **Milestone 2**: `Commands` buffers and their flush order, provisional handles, `Store<C>`, failure semantics with
  buffers discarded, `@Flush`.
- **Milestone 3**: aspects (aspect-only reads), `Query` parameters and per-instance cursor pools (one per worker).
- **Milestone 4**: no-entity and interval systems, the defined order, ordering and phase edges, entry/exit and
  barrier nodes, `@GroupingAnnotation(parallel = ...)` on the shipped groups.
- **Milestone 5**: activation flags read by the scheduler, a system's own tick (a `@Parallel` standalone system runs
  on the workers), `commands.activate`/`deactivate`.
- **Milestone 6**: value slots and provider/consumer edges (the value resource keys).
- **Milestone 7**: the change counter advanced atomically at system start, per-system stores carrying the start
  stamp (one per worker here), latest stamp per table raised once per chunk.
- **Milestone 8**: observers dispatched at flushes, including a `@Flush` barrier run on a worker.
- **Milestone 9**: `RelationStore<C>` access (a writable one is rejected on `@Parallel`).
- **Milestone 10**: `commands.spawn` in per-worker buffers.

## Prerequisites from gaia and inject

Relied on, all present in the published inject 0.1.1: `@PreDestroy` on the `@Singleton` engine, invoked by
`Injector.close()`; `Injector.builder().bind(EngineConfig.class, ...)` replacing the `@Default` binding. gaia-processing
0.1.2 for the new checks. Missing: none.

## Test requirements

**Processor tests** (gaia-processing-testing), each a compile error on the offending element unless noted:

- `@Parallel` on a no-entity system, a provider, an observer or a non-system method.
- `@Parallel` with a writable `Store<C>` or `RelationStore<C>` parameter.
- `@Parallel` with `@Read Store<C>` where the system writes `C` (writable parameter or `@Writes(C.class)`).
- `@Reads`/`@Writes` on an observer or a non-system method; a primitive, array or `void` key; the same key in both.
- Generated-source tests: access constants for every parameter kind and annotation, `run(Table, int, int)` and
  `newWorkerInstance` only for `@Parallel` systems, no raw or unchecked code under `-Xlint:all -Werror`.

**Runtime unit tests** (`ecs`): conflict rules (write/write, read/write, read/read none, same host, exclusive no-entity
system, provider exclusivity kept by its implicit value access, `@Reads({})` lifting exclusivity); conflict edges
follow the defined order; transitive reduction against a brute-force closure on random DAGs of up to 64 nodes; ready
queue and counts with simulated nodes; chunk planning (boundaries never cross tables, cover every row once, fixed for
a given `R` and `P`); worker count validation; a virtual-thread factory, a factory returning `null` or a started
thread fail engine build with a clear message.

**End-to-end tests** (`ecs-tests`), with 3 workers unless stated:

- *Concurrency observed*: two independent heavy systems overlap in time (each records start/end nanos); conflicting
  systems never overlap (an `AtomicInteger` per key asserts mutual exclusion over 10 000 ticks).
- *Sequential equivalence*: a scene of 20 systems over 8 components, with `@Parallel` systems, commands (create,
  destroy, add, remove, spawn, activate), provided values, `@Changed` systems and a `@Flush`, yields the same world
  (every component value, every handle, stamps seen by `@Changed` systems) after 500 ticks with 0, 1, 3 and 7 workers,
  compared through stores.
- *Group switch*: `@Render` systems run on the loop thread; with `parallel(Render.class, true)` they may run
  elsewhere; `parallel(Update.class, false)` keeps `@Update` on the loop thread while a `@Parallel` system in it still
  uses the workers.
- *Without a factory*: no thread is created (thread count before and after engine build), `@Parallel` runs in one
  chunk.
- *Failures*: a system throwing on a worker, a chunk throwing, two systems throwing in one tick (first rethrown,
  other suppressed), an `Error`; each tick returns within 1 s, discards the buffers since the last flush, and the next
  tick runs normally; repeated over 1 000 ticks with a failure every 10th.
- *Lifecycle*: `injector.close()` and `Engine.close()` terminate every worker (joined), `close()` twice is a no-op,
  `close()` and `tick` from inside a tick throw `IllegalStateException`, `tick` after `close()` throws.
- *Visibility*: a provider on one worker and its consumer on another; values provided in one tick read in the next.
- *Handles*: a `@Parallel` standalone system ticked through its handle uses the workers; activation toggled through
  commands in a parallel group applies at the flush.

**Exact zero-allocation test** extended: engine with 3 workers created by a recording `ThreadFactory`; a parallel
`@Update` with independent systems, a `@Parallel` system recording create/destroy churn through its per-worker buffer,
a `Query` used inside a `@Parallel` system, a provided value, a `@Changed` system and a `@Flush`; plus a sequential
`@Render`. After 20 000 warm-up ticks, the allocated bytes of the loop thread and of each worker
(`com.sun.management.ThreadMXBean.getThreadAllocatedBytes`) over 1 000 ticks sum to exactly zero, ticks between which
the workers park included.

## Acceptance criteria

### Functional

- Every test above passes under `./mvnw verify`, with the parent's checks (Error Prone, NullAway, Checkstyle).
- The end-to-end suites of Milestones 1 to 10 also pass with 3 workers configured (they run in
  both modes).

### Performance

All benchmarks: `@Fork(3)`, `@Warmup(iterations = 5, time = 1 s)`, `@Measurement(iterations = 10, time = 1 s)`,
throughput mode, one operation = one tick, `-Xms4g -Xmx4g -XX:+AlwaysPreTouch`, run with `-prof gc`. Participants
`P = workers + 1` take the values 1, 2, 4 and 8; `P = 1` is the engine without a `ThreadFactory`. Speed-up
`S(P) = score(P) / score(1)`, from the mean scores; a score counts only if its 99.9 % confidence half-width is below
5 % of the mean, otherwise the run is repeated. Gates apply to every `P` not above the machine's physical core count
(the report states it); the review machine has at least 8 physical cores.

`ParallelScalingBenchmark` workloads:

- `parallelHeavy`, 1M entities: one `@Parallel` system `simulate(Particle, @Read Field, @Delta float)` doing 16
  dependent multiply-add steps per entity. Gate: S(2) ≥ 1.8, S(4) ≥ 3.4, S(8) ≥ 6.0.
- `parallelHeavy`, 100k entities: the same system. Gate: S(4) ≥ 3.0, S(8) ≥ 5.0.
- `parallelLight`, 1M entities: one `@Parallel` `move(Position, @Read Velocity, @Delta float)`, memory-bound. Gate:
  S(2) ≥ 1.5, S(4) ≥ 2.0; S(8) reported (memory bandwidth bounds it).
- `independentSystems`, 100k entities in one table holding `C0..C7`: 8 hosts with one `@Update` system each, writing
  its own component with the heavy body. Gate: S(2) ≥ 1.8, S(4) ≥ 3.4, S(8) ≥ 6.0.
- `chains`, 100k entities: 16 systems in 4 independent chains of 4 conflicting systems, heavy body (ideal speed-up 4).
  Gate: S(4) ≥ 3.2, and S(8) ≥ 0.95 × S(4) (idle workers cost nothing measurable).
- `coordination`, no entity: 8 no-op no-entity systems declaring `@Reads({})`. Reported: ns per tick for each P, the
  fixed cost of a parallel tick.
- `breakEven`: `parallelLight` at 1k, 10k and 100k entities. Reported: the smallest count where S(4) > 1.

- **Against the flyweight baseline**: each of `parallelHeavy`, `parallelLight` and `independentSystems` has a
  hand-written baseline with the same flyweight structure, the same chunks and P platform threads synchronized by a
  hand-written spin-then-park barrier. Ratio engine / baseline ≥ 0.90 at every gated P (≥ 0.85 for `parallelLight`).
  The ratio to the idiomatic hand-written parallel SoA loop is reported.
- **Sequential paths unchanged**: with no `ThreadFactory`, Milestone 1's per-entity iteration benchmark and every
  earlier milestone's benchmark still meet their own thresholds, and score at least 0.98 × their result before this
  milestone on the same machine.
- **`FalseSharingBenchmark`**: `parallelLight` at 1M entities and P = 4 and 8, in two variants: `fresh` (engine built
  once per trial) and `afterFullGc` (three `System.gc()` calls in `@Setup(Level.Iteration)`), each forked with G1 (the
  default) and with `-XX:+UseParallelGC`. Gate: `afterFullGc` ≥ 0.95 × `fresh` for each collector and P. If the gate
  fails, this milestone adopts one of the vision's remedies (re-allocating per-worker state on its worker after a full
  collection, or padded flyweights generated as subclasses of non-final components), records the choice in a decision
  record, and the gate must then pass.
- **Allocation**: `gc.alloc.rate.norm` < 0.01 B/op for every workload and every P, and the exact zero-allocation test
  above.
