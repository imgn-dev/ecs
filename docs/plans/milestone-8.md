# Plan: Milestone 8

Implements [Milestone 8](../milestones/milestone-8.md) (observers) on the Milestone 7 code. The milestone document is
the specification; this plan settles how, and the details the milestone leaves open. It was written while Milestone 4
was being finished, against the plans of Milestones [5](milestone-5.md), [6](milestone-6.md) and [7](milestone-7.md);
where their code ends up different (`GeneratedSystem`'s host constructor, the activation operations of the command
buffer, `Values`, the counter, `begin()`, the clamp, the per-operation presence of Milestone 7's stamping), the owning
step adapts this plan to it and records the difference.

## Order of work

Milestone 8's branches start once Milestone 7 is complete on `ecs-design`, its review fixes included. Four branches
off `ecs-design`, each a worktree under `.claude/worktrees/`, squashed and merged back:

1. `m8-runtime` (step 1) and `m8-processor` (step 2), started in parallel; `m8-runtime` merges first. The runtime's
   additions are new types and members plus the rounds in the flush and in `World` and `Store` calls, exercised by
   hand-written observers in `ecs`'s tests; with no observer contributed, every existing path behaves as before
   (one array read and branch per operation), so it passes `./mvnw clean verify` alone. The processor builds against
   the contract below with the runtime types declared in its test stubs, but its generated observers extend
   `GeneratedObserver` and take `EventBatch`, which `ecs-tests` and `ecs-benchmarks` compile against the real
   runtime: before its final verify, `m8-processor` merges `ecs-design` (with `m8-runtime`) into itself and makes the
   full build pass, so it merges green.
2. `m8-e2e` (step 3), after both: end-to-end tests and `ZeroAllocationTest`.
3. `m8-bench` (step 4), after both, in parallel with step 3: `ObserverBenchmark`, its allocation tests and the
   non-regression runs.
4. Step 5 (records) on `ecs-design`.

`./mvnw clean verify` passes on each branch before it merges, and on `ecs-design` after each merge.

### Plan check amendments

The [plan check](../reviews/milestone-8-plan-check.md) found no blocker; these points override the steps below:

- Step 2 exempts observers from every system-only check, each with a test: `HostStep.checkAspectAnnotations`
  (aspect annotations on an observer and its parameters), Milestone 6's value placement, Milestone 7's
  `@Changed`/`@Added` placement, Milestone 4's misplaced-annotation check (`@Interval`, `@Flush`, `@Before`, `@After`
  on an observer get one observer-specific error, not a second "add a group or phase annotation"), and
  `SystemChecker`'s kind rule (an observer is never a no-entity system: `@EntityId` and exclusion-only filters are
  valid on it).
- `GeneratedObserver`'s match array grows for every new table (`match(int tableId, boolean matches)` called by the
  tables listener for each table), so it never reads past its end.
- Add events are deduplicated on the full entity handle (index and generation), never the index alone; create
  events need no deduplication.
- Create runs that hold an observed removal are applied one operation at a time, like runs on existing entities.
- `CommandBuffer` gains `drain()`, which clears operations and value tables but keeps the range, applied and
  resolved records; unit-tested.
- Capturing into a side buffer copies only the stamps that buffer tracks, and `track()` reaches the side buffers, so
  Milestone 7's "both tables track or neither" holds.
- Each table carries a precomputed "destroy observed" flag set by the tables listener, so a destroy costs one branch.
- Milestone 7's per-operation presence is computed for observed added components too, not only tracked ones.
- `EngineImpl` calls `observers(context)` before `context.built()`.
- `ObserverInfo`'s default `all()` is the observed component plus every component parameter; the contribution always
  chains `withAspect` when an observer has a `@Nullable` parameter.
- `begin()`/`since()` are generated for an observer whose only change filter is on a `Query` parameter.
- The between-ticks failure path of `World` and `Store` calls is new: it discards pending events, side buffers and
  observer buffers and resets the guard depth.

## Contract between generated code and the runtime

Steps 1 and 2 run in parallel, so they share these signatures exactly. Everything else is the owning step's choice.

```java
// be.imgn.ecs
@Retention(CLASS) @Target(METHOD) public @interface OnAdd { Class<?> value() default void.class; }
@Retention(CLASS) @Target(METHOD) public @interface OnRemove { Class<?> value() default void.class; }
@Retention(CLASS) @Target(METHOD) public @interface OnCreate {}
@Retention(CLASS) @Target(METHOD) public @interface OnDestroy {}

// be.imgn.ecs.spi
public enum ObserverEvent { ADD, REMOVE, CREATE, DESTROY }

public abstract sealed class MemberInfo permits SystemInfo, ObserverInfo { ... }

public final class ObserverInfo extends MemberInfo {
    public ObserverInfo(String host, String method, int declarationIndex, ObserverEvent event,
            @Nullable String observed, String... components);     // NPE on null (observed aside); IAE when
                                                                    // observed is null for ADD/REMOVE or set for
                                                                    // CREATE/DESTROY
    public ObserverInfo withAspect(String[] all, String[] none, String[] any);   // copies, NPE on null
    public ObserverInfo withChanges(String[] changed, String[] added);
    public ObserverInfo withCaptured(String[] captured);
    public ObserverEvent event();
    public @Nullable String observed();
    public List<String> components();     // component parameters, in order (@Nullable ones included)
    public List<String> all();            // default: observed (if any) + the non-@Nullable components
    public List<String> none();
    public List<String> any();
    public List<String> changed();
    public List<String> added();
    public List<String> captured();       // REMOVE/DESTROY: every component parameter and every component of
                                          // changed/added; empty for ADD/CREATE
}

public abstract class SystemContribution {                  // Milestones 1 and 6, plus:
    public GeneratedObserver[] observers(EngineContext context) { return new GeneratedObserver[0]; }
}

public abstract class GeneratedObserver {
    protected GeneratedObserver(ObserverInfo info, Object host);   // NPE on null
    public final ObserverInfo info();
    public final Object host();
    protected boolean[] matches;                    // indexed by table id; starts empty (length 0 is never read:
                                                    // match() runs for every table before its first event)
    public final void match(int tableId);           // engine-only; grows matches to cover tableId, sets it
    protected final int begin();                    // Milestone 7's semantics: since := last start (or the first-run
    protected final int since();                    // threshold); advance; record and return the start
    protected final void end();                     // advance once; in the finally of a begun batch
    public final void attach(StoreSupport stores);  // engine-only, at build
    public final void clampStart(int floor);        // engine-only
    public abstract void dispatch(EventBatch batch);
}

public final class EventBatch {
    public EventBatch();                            // engine-only; grows by doubling, keeps its capacity
    public int size();
    public long entity(int i);
    public int tableId(int i);
    public Table source(int i);
    public Table table(int i);
    public int row(int i);
}
```

`withAspect` chains first, then `withChanges` (when a list is non-empty), then `withCaptured` (removal observers with
anything to capture), each only when it differs from the default, as Milestone 4's copies do. The processor folds
`@Changed`/`@Added` components into `all` as for systems (Milestone 7).

**Contribution.** A contribution of a host with observers keeps the host in a field, taken from the provider once by
whichever of `create` and `observers` the engine calls first (the engine calls `create` then `observers`, once each),
so systems and observers share one instance. `observers` resolves its own component ids (`context.componentId`, per
observer, so a missing descriptor names it), builds each `ObserverInfo` in a local, then the buffer
(`context.commands(info)`), stores (`context.storeComponentId(info, ...)`), queries (`context.query(info, ...)`,
Milestone 7's six-array form when filtered) and value slots, and returns the observers in declaration order. A host
with only observers gets a contribution whose `create` returns an empty array. Observers' value uses join `values()`
(`provides = false`).

**Generated observer** `$Host$$method$$Observer extends GeneratedObserver` (public final, the host's package): a
constructor `(ObserverInfo info, Host host, ids..., Commands?, stores..., queries..., slots...)` in the order of
Milestone 6's systems; `$C$$Impl` instances as fields; `dispatch(EventBatch batch)` in this order:

1. `int start = begin(); int since = since();` when the observer writes a component (a non-`@Read` component
   parameter or a writable `Store`) or has a change filter; `storeN.stamp(start)` per writable `Store` parameter.
2. Milestone 6's value reads and checks, once per batch.
3. `Queries.begin(qN)` (or `Queries.begin(qN, since, start)` when filtered) per `Query` parameter.
4. `try {` the loop `}` with a `finally` that raises the last table run's latest stamps when touched, calls
   `Queries.end(qN)` per `Query` parameter and `end()` when it called `begin()`. A `finally` exists whenever any of
   these does.

The loop, per element `i`: `if (!matches[batch.tableId(i)]) continue;` then the change filter row test
(`Stamps.within(stamps[row], since, start)` on `batch.table(i)`'s stamp cells, OR within a list, AND across them);
when `batch.table(i) != current`: the previous run's latest stamps raised when touched, `$attach` of every component
instance, the stamp locals of every written component; when `batch.source(i) != currentSource`: the `@Nullable`
presence locals (`source.column(idN) >= 0`); then `$row`, `$load`, `$snapshot` (tracked accessor members), the call,
and Milestone 7's write-back (`$store` or `$storeChanged` with the stamp), `@Read` components loaded only, a
`@Nullable` one passed as `pN ? cN : null`. `Queries.reset(qN)` after every call. A `catch (Throwable)` stamping the
current row through `$accessorsChanged()` exists only when a written component has accessor members (Milestone 7's
rule). Removal observers have only `@Read` components, so they never stamp through write-backs. `@EntityId` is
`batch.entity(i)`.

## Step 1: runtime (`ecs`)

### Public API (`be.imgn.ecs`)

- **`OnAdd`, `OnRemove`, `OnCreate`, `OnDestroy`**, documented: the observed component, filters, parameters, timing
  (between ticks before the call returns, during a tick at the flush), rounds and event order, the dead handle in
  removal observers, `@OnCreate` after `world.create()` seeing no component, cascades and their bound, failures, the
  guard, no handle, no group. The package documentation gains an "Observers" section.
- **The observer guard** messages on `World`, `Store`, `SystemGroup.tick`, `SystemHandle.tick`, handles'
  `activate()`/`deactivate()`: "… cannot be called from an observer; record it through the observer's Commands" (or
  "take a Query/Store parameter" for the setup calls).

### SPI (`be.imgn.ecs.spi`)

- `ObserverEvent`, `ObserverInfo`, `MemberInfo`'s permit, `SystemContribution.observers`, `GeneratedObserver`,
  `EventBatch` as in the contract. `GeneratedObserver` shares Milestone 7's start logic with `GeneratedSystem` through
  a package-private helper, so the two never drift.

### Internal (`be.imgn.ecs.internal`)

- **`Observers`** (one per engine, built at engine build after the systems, before the first tick): every
  `GeneratedObserver` sorted by (host binary name, declaration index); per component id, the removal and add
  observers and whether any observes it (`boolean[] removeObserved`, `boolean[] addObserved`, plus
  `createObserved`/`destroyObserved` flags), so an unobserved operation costs one array read and branch; the
  observers' buffers in observer order; matching registered as a tables listener (each observer's masks, Milestone
  3's `Table.matches`, calling `match(tableId)`) and run over the existing tables at build. Until engine build the
  world holds no `Observers` (its hooks test empty per-component arrays), so `World` changes before it fire nothing.
- **Side buffers**: one per removal event key, (`REMOVE`, component) and `DESTROY`, holding the union of the
  `captured()` lists of its observers: a `Table` built from those components' descriptors with an id outside the
  world's (never registered, never matched), tracking every captured component that is tracked in the world
  (Milestone 7's `Table.track`), so stamp cells travel with the values. Capture: `append(entity)`,
  `copyComponent(id, row, source, sourceRow)` per captured component the source table holds (stamps included), the
  source table id and row recorded beside it; cleared after dispatch. Capacity grows by doubling and is kept.
- **Add and create events**: per observed component, an `EventBatch` under construction holding entity handles;
  dedup through a per-observed-component `int[]` of round numbers indexed by entity index (grown with the entity
  records), and one for creates, so dedup is O(1) and allocation-free in steady state. At dispatch, each add or create
  batch is resolved once per round: entities no longer alive, or no longer holding the component, are dropped; the
  rest get their current table, table id and row. Every observer of that event shares the resolved batch.
- **Rounds**: `Observers.round()` dispatches the pending events of one round, in the order `REMOVE` (observers in
  observer order, each with its component's side buffer), `DESTROY`, `CREATE`, `ADD`, then clears them. Hooks, each
  behind its one-branch test:
  - `CommandBuffer.apply`: a destroy captures (`REMOVE` per held observed component, then `DESTROY`) before the row
    goes; a create records a create event; a run's adds record add events by Milestone 7's per-operation presence
    (an add of a component the entity held just before is an overwrite, no event); a run's removals capture before
    the move. A run holding an observed removal is applied one operation at a time (Milestone 7's `addFrom` path),
    so each capture sees the values as they are at that operation; other runs keep their single move.
  - `WorldImpl` structural calls between ticks and the immediate `Store` calls (`addValue`, `addDefault`, `remove`,
    `destroy`, `create`): the same hooks; each call is one round.
- **Flushes and passes**: `Flusher.flush` dispatches the round after each buffer it applies, then runs passes: each
  pass applies, in observer order, every observer buffer holding records, each as a further round followed by its
  dispatch, until a pass applies none; more than 1,000 passes throws `IllegalStateException` naming the observers
  whose buffers held records in the last pass. Observer buffers stay in the flush's set of buffers: their ranges,
  resolution arrays and apply positions are reset with the others after the last pass (or discarded on failure), so
  Milestone 2's provisional-handle rule spans the passes. Between ticks, a `World` or `Store` call runs its round then
  the passes through the same code, and so does the `world.commands()` flush at the last cursor close and a system's
  own tick's flush.
- **Recording flags**: the engine sets an observer's buffer's `recording` flag right before its `dispatch` and clears
  it right after, in a `finally`. The `world.commands()` buffer's flag is cleared before its flush (already
  Milestone 3's order; asserted by a test). An observer's `Store` parameters are owned by its buffer, so Milestone 2's
  `checkOwnerRunning` gives the write rules.
- **The guard**: `WorldImpl.observerDepth`, incremented around each `dispatch`. Checked by structural `World` calls,
  `Store.checkStructural` (through `StoreSupport`, a new abstract `boolean observing()` implemented by the engine),
  `world.commands()`, `world.query`, `world.store`, `trim()`, `SystemGroup.tick` and `SystemHandle.tick` (after the
  delta and tick-running checks, before the open-cursor check), and handles' `activate()`/`deactivate()`. A
  package-private hook sets the depth for the unreachable observer-before-cursor case of the check-order test.
- **Queries of observers**: `context.query(observerInfo, ...)` builds a `QueryState` marked uncounted: its pooled
  cursors never touch the world's open-cursor count, so they freeze nothing and never apply `world.commands()`.
- **Failures**: an observer throwing, or a pass throwing under the resolution rule, propagates out of `Flusher.flush`;
  the caller's existing failure path (a group's `discard()`, a between-ticks call's) also clears the pending events
  and side buffers, discards every observer buffer, resets the guard depth, and rethrows the first throwable. The
  world stays usable.
- **Change detection**: `Observers` tracks every component of every observer's `changed()`/`added()` at build
  (Milestone 7's `track`); `attach(StoreSupport)` on every observer at build; Milestone 7's clamp also calls
  `clampStart(F - 1)` on every observer and runs its check at the start of each between-ticks round.
- **Values**: Milestone 6's `Values` maps uses to systems and observers by (host, method); observer uses consume
  only.
- **`EngineImpl`**: calls `observers(context)` on every contribution after `create`, keeps the observers out of the
  `Schedule` and out of the handles (`engine.system(Host.class, "observer")` is an unknown system), and hands the
  `Observers` to the world.

### Unit tests

The milestone's runtime unit tests in `ecs/src/test`, with hand-written observers: side buffer growth and capture of
exactly the captured columns (and stamps); dedup of add and create events; dispatch order across events and
observers; the pass bound and its message; the batch loop attaching once per table run (counted through a probe
table); `match` growing the array; `begin()`/`end()` only for writing or change-filtered observers, `end()` on a
throwing batch; the clamp extended with idle and never-run observers, a world driven only by `World` calls between
ticks, and a rejected `tick` from an observer; ranges kept across passes; the check-order test with the observer
check; one coalesced run kept when no removal is observed, one-at-a-time when one is.

## Step 2: processor (`ecs-processor`)

- **Discovery**: an `ObserverStep` (or `HostStep`'s discovery extended) finds methods carrying the four annotations
  through `annotations()`, so a host with only observers is a host; its contribution is generated with an empty
  `create`.
- **Model**: `ObserverModel` (event, observed component, component parameters with `@Read`/`@Nullable`, `@EntityId`,
  `Commands`, stores, queries, `World`, value parameters, the aspect from Milestone 3's `AspectReader` with
  Milestone 7's filters, the captured list).
- **Checks**, each with its compile-error test, reported on the annotation or parameter: the milestone's list (two
  observer annotations; an observer annotation with a group or phase annotation, `@Standalone`, `@Interval`, `@Flush`,
  `@Before`/`@After` or a value annotation; `@Delta`; non-`void`; `@OnAdd`/`@OnRemove` with no component parameter and
  no `value`; `value` naming a non-component; the observed component as a `@Nullable` parameter; `value` naming a
  component that is also a `@Nullable` parameter; a component parameter without `@Read` in `@OnRemove`/`@OnDestroy`;
  an impossible filter, the observed component excluded); unique member names across systems and observers, in
  either declaration order and with a standalone system; the interception check on observer methods and on the class
  of a host with only observers, with Milestone 1's real inject intercepting annotation.
- **Generation**: the observer classes, `observers(context)` and the host field in the contribution, observers'
  `ValueUse`s, as in the contract.
- **Tests**: the milestone's processor tests; generated sources for each event kind and each parameter kind compiled
  under `-Xlint:all -Werror`, both shapes for a written component; the `finally` holding `Queries.end` and `end()`.

## Step 3: end to end (`ecs-tests`)

Every end-to-end test of the milestone, in `be.imgn.ecs.tests.observers`, with the milestone's `HealthRules`,
`Bookkeeping`, `Audio`, `Freeze`, `Corpse`, `Exploding`, `Vec2` and `ListenerPosition`, reusing `Health`, `Enemy`,
`Position` and `Frozen` from `be.imgn.ecs.tests.components`. `ZeroAllocationTest` extended with the milestone's
workload, exactly 0 bytes.

## Step 4: benchmarks (`ecs-benchmarks`)

- **`ObserverBenchmark`**, single-shape in both shapes, with the milestone's four cases, baselines and thresholds, its
  allocation test in `src/test` (exactly 0 bytes per thread) and an equivalence test against the baselines. The report
  tool learns the cases and the `churnUnobserved` ratio.
- **Non-regression**: `IterationBenchmark` (Milestone 1's rule, after/before ≥ 0.95) and, reported,
  `CommandsBenchmark` and `WorldChurnBenchmark` (the flush and the structural calls gain the one-branch hooks), on
  the build before this milestone and after, same machine and settings.
- Results go to `docs/benchmarks/milestone-8.md`.

## Step 5: records

- `docs/benchmarks/milestone-8.md`, `docs/PROGRESS.md`.
- [DECISIONS.md](../DECISIONS.md) lines and an amendment to [batched-observers](../decisions/batched-observers.md)
  for the decisions below it does not cover.
- The milestone's API sketch amended where the code differs.

## Decisions taken by this plan

1. **`ObserverInfo` is built through `with...` copies**, as `SystemInfo` is: one constructor holding the milestone's
   eleven values would break Checkstyle's seven-parameter limit.
2. **`EventBatch.source(i)`** gives the table that `tableId(i)` names, so `@Nullable` presence needs no world lookup
   in generated code.
3. **One side buffer per removal event key** (`REMOVE` per component, `DESTROY`), holding the union of its observers'
   captured components: a destroy copies each value at most once per key.
4. **Runs holding an observed removal apply one operation at a time**; others keep Milestone 2's single move, so
   unobserved churn keeps its speed.
5. **Dedup by round-number arrays indexed by entity index**: O(1), allocation-free once grown.
6. **The contribution caches its host** so `create` and `observers` share one instance.
7. **Observer queries are uncounted** `QueryState`s, rather than a flag checked at every cursor open.
8. **The guard is one depth counter in `WorldImpl`**, reached by stores through `StoreSupport.observing()`.
9. **End-to-end types live in `be.imgn.ecs.tests.observers`.**
10. **`m8-runtime` merges first**, and `m8-processor` merges `ecs-design` in before its final verify.

## Exit

- `./mvnw clean verify` passes from a local repository holding no `be.imgn.ecs` artifact.
- Every test the milestone lists passes; every processor check has its compile-error test.
- Every allocation test reads exactly 0 bytes.
- Every benchmark meets its threshold, and the non-regression ratios hold.
- An implementation review by a separate agent, its blockers and majors fixed.

## Runtime notes for the processor

What `m8-runtime` built, which the generated code follows exactly:

- **`ObserverInfo(host, method, declarationIndex, event, observed, components...)`**: `observed` is the observed
  component's binary name for `ADD`/`REMOVE` and `null` for `CREATE`/`DESTROY` (IAE otherwise); `components` are the
  component parameters in order, `@Nullable` ones included. The default `all()` is the observed component followed by
  every component parameter (duplicates dropped): chain `withAspect(all, none, any)` whenever an observer has a
  `@Nullable` parameter or an aspect annotation, then `withChanges(changed, added)` when a list is non-empty, then
  `withCaptured(captured)` for a removal observer with anything to capture (`withCaptured` on `ADD`/`CREATE` throws
  ISE). `captured` lists every component parameter and every component of the change filters.
- **Declaration indices** number the host's members, systems and observers alike, in declaration order. The engine
  keys buffers by (host, declaration index, kind), so separate numberings would also work, but the order of
  observers (host binary name, declaration index) follows them.
- **`GeneratedObserver(ObserverInfo info, Object host)`**; `match(int tableId, boolean matched)` is engine-only and
  called for every table. The match flags are **not a field**: Checkstyle's `VisibilityModifier` rules out a
  protected array, so generated code reads `protected final boolean[] matches()` once into a local at the top of
  `dispatch` (`var matches = matches();`); the array is replaced only when a table is created, which never happens
  during a dispatch.
- **`begin()`, `since()`, `end()`** as in the contract: `begin()` and `since()` share `GeneratedSystem`'s
  implementation; `end()` advances the counter once, in the `finally` of a begun batch.
- **`EventBatch`**: `size()`, `entity(i)`, `tableId(i)` (the id of `source(i)`, the table the aspect is matched
  against), `source(i)`, `table(i)`, `row(i)`. For additions and creations `table(i) == source(i)`; for removals and
  destructions `table(i)` is the engine's side table, one per removal event key, whose columns are the union of the
  captured components of that key's observers: a component the captured entity's `source(i)` lacks has a stale cell,
  so `@Nullable` presence is read from `source(i)` (`source.column(idN) >= 0`). The side table tracks exactly the
  captured components the world tracks, and its stamp cells are copies of the source row's.
- **`SystemContribution.observers(EngineContext)`** returns `new GeneratedObserver[0]` by default; the engine calls
  `create` then `observers` once each, on every contribution, before the context is closed, so `observers` may call
  `context.commands(info)`, `context.query(info, ...)` (both forms), `context.storeComponentId(info, ...)`,
  `context.componentId(...)` and `context.value(...)` with an `ObserverInfo`.
- **Recording**: the engine sets the observer's buffer's `recording` flag around `dispatch`, so stores owned by it
  write only then (`Store.checkOwnerRunning`).
- **Values**: observers' `ValueUse`s join `values()` with `provides = false`; the engine checks them and gives them no
  schedule edge.
- **The guard**: `Store.checkStructural()` throws ISE while an observer runs (`StoreSupport.observing()`, a new
  abstract method), before the frozen checks; generated stores need no change.
- **Query parameters** of observers are parameter queries (`Queries.begin`/`reset`/`end` as for systems): their
  cursors never count toward the world's open cursors.
- **Unchanged generated code** keeps passing: no generated code uses the new types yet; the observers of
  `ObserversTest` in `ecs`'s tests show the dispatch shape (match flags read once, `begin`/`end` around the loop).
