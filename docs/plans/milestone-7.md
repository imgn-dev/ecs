# Plan: Milestone 7

Implements [Milestone 7](../milestones/milestone-7.md) (change detection) on the Milestone 6 code. The milestone
document is the specification; this plan settles how, and the details the milestone leaves open. It was written
while Milestone 4 was being implemented, against the plans of Milestones [4](milestone-4.md), [5](milestone-5.md) and
[6](milestone-6.md); where their code ends up different (the group runner's flush indices and failure path, a
system's own tick, the interval prelude, value reads in `run`, `GeneratedSystem`'s constructor), the owning step
adapts this plan to it and records the difference.

## Order of work

Milestone 7's branches start once Milestone 6 is complete on `ecs-design`, its review fixes included. Four branches
off `ecs-design`, each a worktree under `.claude/worktrees/`, squashed and merged back:

1. `m7-runtime` (step 1) and `m7-processor` (step 2), started in parallel; `m7-runtime` merges first. The runtime's
   additions are new types and members only (no generated code calls them yet), so it passes `./mvnw clean verify`
   alone. The processor builds against the contract below with the runtime types declared in its test stubs, but the
   code it generates calls `begin()`, `Table.changedStamps` and `Queries.begin(query, since, start)`, which
   `ecs-tests` and `ecs-benchmarks` compile against the real runtime: before its final verify, `m7-processor` merges
   `ecs-design` (with `m7-runtime`) into itself and makes the full build pass, so it merges green.
2. `m7-e2e` (step 3), after both: end-to-end tests and `ZeroAllocationTest`.
3. `m7-bench` (step 4), after both, in parallel with step 3: `ChangeDetectionBenchmark`, its allocation tests and the
   non-regression runs.
4. Step 5 (records) on `ecs-design`.

`./mvnw clean verify` passes on each branch before it merges, and on `ecs-design` after each merge.

### Plan check amendments

The [plan check](../reviews/milestone-7-plan-check.md) found no blocker; these points override the steps below:

- Every add stamps where it is applied, from whether the entity held the component just before that add: the
  `CommandBuffer.apply` runs, `createInto`, the one-at-a-time `addFrom` path, `moveEntity` with `copyAdded`, and
  `addValue`/`addDefault`. `Table.append` initialises the stamp cells of the new row, so a reused row never reads
  stale stamps. A run that removes and re-adds a component stamps it as a fresh add (`added` and `changed`); step 5
  records this in change-detection.md.
- A pass is tied to a per-query open count covering pooled and dedicated cursors; a unit test runs a pass through a
  dedicated `newCursor()`.
- Non-regression at after/before ≥ 0.95 is gated only on Milestone 1's `IterationBenchmark`, as the milestone says;
  `GroupOverhead`, `Commands` and `CursorScan` ratios are reported, and their existing gates against hand-written
  baselines still hold (the baselines stay as they are; the owner's threshold rule applies to a miss). Only the loop
  thread advances the counter, so it uses the weakest ordering that is correct (a plain or release-ordered store),
  not a fully fenced `getAndAdd`.
- A filter component that is not a parameter (`@Changed(Health.class) void refresh(HealthBar bar)`) gets a
  constructor id in the generated system, resolved in the contribution's `create` like the parameter ids.
- `runStamping` keeps one touched flag per tracked written component, so an unchanged component's latest stamp does
  not move.
- The generated catch stamps only components that are tracked, have accessor members, and are present (the
  `@Nullable` presence local).
- An engine-internal seam (package-private) seeds the counter and the last clamp for the clamp and int-wrap unit
  tests.
- An `ecs-tests` case runs the comparing `Store.write` cases (`-0.0f`, another NaN payload, a `double`, an equal but
  distinct reference) through a generated `$C$$Store`.

## Contract between generated code and the runtime

Steps 1 and 2 run in parallel, so they share these signatures exactly. Everything else is the owning step's choice.

```java
// be.imgn.ecs
@Retention(CLASS) @Target({METHOD, PARAMETER}) public @interface Changed { Class<?>[] value(); }
@Retention(CLASS) @Target({METHOD, PARAMETER}) public @interface Added { Class<?>[] value(); }

public final class Aspect {                          // Milestone 3, extended
    public Aspect changed(Class<?>... components);   // IAE when empty; NPE on null; one group per call
    public Aspect added(Class<?>... components);     // likewise
    public List<Set<Class<?>>> changedGroups();      // unmodifiable, in call order; equals/hashCode/toString use them
    public List<Set<Class<?>>> addedGroups();
}

// be.imgn.ecs.spi
public final class Stamps {
    public static boolean newer(int stamp, int since);              // stamp - since > 0
    public static boolean within(int stamp, int since, int until);  // since < stamp < until, wrap-aware
}

public final class Table {                           // Milestone 1, plus:
    public int @Nullable [] changedStamps(int componentId);   // null where untracked, and for tags
    public int @Nullable [] addedStamps(int componentId);     // null where untracked
    public int latestStamp(int componentId);                  // undefined where untracked (never read there)
    public void raiseLatestStamp(int componentId, int stamp); // wrap-aware max
}

public abstract class StoreSupport {                 // Milestone 2, plus:
    public final int counter();                      // the world's change counter (volatile read)
    final int advance();                             // package-private: increment-and-get
}

public abstract class Store<C> {                     // Milestone 2, plus:
    protected final boolean owned();                 // true for a store handed to a system (it has an owner)
}

public abstract class GeneratedSystem {              // Milestones 1 and 5, plus:
    protected final int begin();                     // since := last start (or the first-run threshold); advance;
                                                     // record and return the start
    protected final int since();                     // valid after begin()
    public final void attach(StoreSupport stores);   // engine-only, at build
    public final void clampStart(int floor);         // engine-only: a run system's older last start becomes floor
}

public final class SystemInfo {                      // Milestones 1 to 6, plus:
    public SystemInfo withChanges(String[] changed, String[] added);   // copy; binary names; NPE on null
    public List<String> changed();                   // @Changed list of the method (OR), empty when absent
    public List<String> added();                     // @Added list (OR); the two lists AND
}

public interface EngineContext {                     // Milestones 1 to 6, plus:
    Query query(MemberInfo member, String[] all, String[] none, String[] any, String[] changed, String[] added);
}

public final class Queries {                         // Milestone 3, plus:
    public static void begin(Query query, int since, int start);   // a filtered Query parameter's window
}
```

`withChanges` chains right after `withAspect` and before Milestone 4's copies, only when a list is non-empty. The
processor folds every component of `@Changed`/`@Added` into the aspect's `all` (the implied `@With`), so the
`withAspect` arrays already hold them; `withChanges` carries the filter lists alone. Milestone 11 reads
`changed()`/`added()` as declared reads.

**`$C$$Impl` additions**, generated for every data component, per member (field members: compare the field with its
cell, then store it; accessor members: compare the cell with the value `$snapshot()` saved; floats and doubles by raw
bits, other primitives by `==`, references and enums by identity):

```java
public void $snapshot();             // saves each accessor member's cell at the current row; empty without one
public boolean $storeChanged();      // every member as above; true when any differed
public boolean $accessorsChanged();  // accessor members only; `return false;` without one
static boolean $copyInChanged(Health value, Table table, int first, int row);   // compares, copies; any differed
```

**`$C$$Store`**: a `private int stamp` and `public void stamp(int start)`. Its `write`, after Milestone 2's checks
and lookup:

```java
int row = (int) location;
int[] changed = table.changedStamps(componentId());
if (changed == null) {
    $Health$$Impl.$copyIn(from, table, column, row);
} else if ($Health$$Impl.$copyInChanged(from, table, column, row)) {
    int stamp = owned() ? this.stamp : support().counter();
    changed[row] = stamp;
    table.raiseLatestStamp(componentId(), stamp);
}
```

**Generated `run`**, in this order: Milestone 4's interval prelude; `int start = begin();` and `int since = since();`
when the system calls `begin()` (it writes a component parameter or a writable `Store` parameter, or has a change
filter on the method or on a `Query` parameter); `storeN.stamp(start);` per writable `Store` parameter (the system
keeps them in fields of their `$C$$Store` type); Milestone 6's value reads; `Queries.begin(qN, since, start)` for a
filtered `Query` parameter, Milestone 3's `Queries.begin(qN)` for the others; then the loop or the call. A read-only
system without change filters is generated exactly as by Milestone 6.

The per-table dispatch and the stamping body follow the milestone's sketch (`run`, `runPlain`, `runStamping`):

- **Unfiltered, a written component**: `run` calls `runPlain(table, ...)` when no written component has stamp columns
  in the table (one `changedStamps(id) == null` test per written component), else `runStamping(table, ..., start)`.
  `runPlain` is Milestone 6's loop body for one table.
- **Filtered** (`@Changed`/`@Added` on the method): `runStamping` only. `run` skips a table unless, for each filter
  list, some listed component's `latestStamp` is `Stamps.newer` than `since`; the row test (`Stamps.within(stamps[row],
  since, start)`, OR within a list, AND across the two) comes before the `$row` calls.
- **In `runStamping`**: per written component, `int[] changedN = table.changedStamps(idN)` is the per-table "tracked"
  local; a tracked one gets `$snapshot()` before the call (when it has accessor members) and `if (cN.$storeChanged())
  { changedN[row] = start; touched = true; }` after it; an untracked one keeps `$store()`. A `@Nullable` written
  component is also guarded by its Milestone 3 presence local. The loop's `row` is declared before the `try`; a
  `catch (Throwable failure)` that stamps the current row through `$accessorsChanged()` and rethrows is generated only
  when some written component has accessor members; the `finally` raises the latest stamp of each tracked written
  component when `touched`.

## Step 1: runtime (`ecs`)

### Public API (`be.imgn.ecs`)

- **`Changed`, `Added`**, documented: OR within one annotation, AND between them and with the aspect, the implied
  `@With`, the window (`since < stamp < start`), tags only in `@Added`, and that values (Milestone 6) are not tracked.
- **`Aspect.changed`/`added`** and the group accessors, as in the contract.
- **`World.query`** checks the filters (IAE): a non-component in a group, a tag in `changed`, a component of a group
  also excluded. The groups imply `with` for their components and count as requirements for Milestone 3's "no
  requirement" check, so `Aspect.with().changed(Health.class)` is accepted.

### SPI (`be.imgn.ecs.spi`)

- **`Stamps`** as in the contract.
- **`Columns`** gains the stamp columns: two `int[][]` indexed by component id (`changed`, `added`), the outer arrays
  `null` while the table tracks nothing; `Table.changedStamps`/`addedStamps` read through the current holder.
- **`Table`**: the contract's members, plus engine-only `track(int componentId, int fill)` (allocates `added`, and
  `changed` for a data component, filled with `fill`, sets the latest stamp to `fill`, builds a new holder). Stamp
  cells follow the rows: `moveRow` copies them for every component both tables track (tracking is per world, so both
  or neither) and raises the target's latest stamp to the moved `changed` (for a tag, `added`) stamp; `swapRemove`
  moves the last row's stamps; `resize` (growth, `trim`) copies them into the new holder. Latest stamps are one
  `int[]` indexed by component id, allocated with the first tracked component.
- **`StoreSupport`** holds the counter itself (an `int` updated through a `VarHandle`'s `getAndAdd`, read volatile):
  `counter()` public, `advance()` package-private for `begin()`; the engine reaches `advance()` through the internal
  access bridge (`ApiAccess`), as other engine-only entry points already are.
- **`Store.owned()`**, **`GeneratedSystem`** (`begin`, `since`, `attach`, `clampStart`), **`SystemInfo.withChanges`**,
  **`EngineContext.query`** (six arrays) and **`Queries.begin(query, since, start)`** as in the contract.

### Internal (`be.imgn.ecs.internal`)

- **Tracking**: `WorldImpl` keeps a per-component `tracked` flag. `track(componentId)` sets it once, calls
  `Table.track` on every existing table holding the component with the current counter, and the tables listener does
  the same for every later table. `EngineImpl` tracks every component of every `SystemInfo.changed()`/`added()` and
  of every filtered `Query` parameter at build, after the systems are created and before the first tick (tables a
  host's `@PostConstruct` populated included); `world.query` tracks its groups' components at build.
- **Counter advances** (each `advance()`): `begin()`; the start of every flush, before its first operation, empty
  buffers included (`Flusher.flush`, the `world.commands()` flush at the last cursor's close); the end of every tick,
  after its final flush on success, and on the failure path after the in-tick state is reset and before rethrowing;
  a system's own tick likewise (an inactive one returns before the clamp check and any advance); a `world.query`
  build (once) and each pass (twice).
- **Stamping structural changes** with the current counter: `CommandBuffer.apply` stamps, for each add of a run, the
  target row's `added` and `changed` when the component was not in the entity's source table, and `changed` only when
  it was (the overwrite); a present tag stamps nothing. `WorldImpl.addValue`/`addDefault` (immediate adds,
  `world.add`) follow the same rule. Each stamp raises the latest stamp.
- **The clamp**: `WorldImpl.clampIfDue()` runs at the start of a group tick and of a system's own tick, after every
  tick check, and at the start of each `world.query` pass. When `counter - lastClamp >= 2^30`, it sets every stamp and
  latest stamp older than F = `counter - 2^29` to F, calls `clampStart(F - 1)` on every system (the engine hands the
  world its systems at build) and clamps every `world.query` state's last start the same way, then records
  `lastClamp`. It allocates nothing. Milestone 8 extends it to observers.
- **Filtered queries** (`QueryState`): the filter lists as `int[][]` of component ids (changed groups, added
  groups) and a window (`since`, `until`). A `Query` parameter's window comes from `Queries.begin(query, since,
  start)`. A `world.query` state keeps its last start: built with the current counter C (`lastStart = C`, then one
  advance); a pass starts when a cursor is opened while none of the query's cursors is open (`P = advance();
  advance(); since = lastStart; until = P; lastStart = P`); outside a pass `count()`/`contains()` use
  `(lastStart, counter() + 1)`. Tables are skipped by latest stamps (OR within a group, AND across groups), rows by
  `Stamps.within`. `count()` walks the rows of the tables not skipped; `contains()` is one record lookup and stamp
  test.
- **Cursors** of a filtered query skip rows and tables by the same tests in `next()`; an unfiltered cursor's `next()`
  keeps Milestone 3's path, behind one branch on a final field, so `CursorScanBenchmark` keeps its gate.

### Unit tests

The milestone's runtime unit tests in `ecs/src/test`, with hand-written tables, systems and stores: `Stamps` across
the overflow; every advance point, a flush advancing before its first operation; `begin()` and the first-run
threshold; the clamp cases (seeded counter, F and F - 1, never-run systems untouched, allocation-free pass, a world
driven only by `world.query` passes and `world.store` writes, idle systems and queries, rejected ticks leaving
everything unchanged); the failed tick's single advance; an inactive own tick changing nothing; stamp columns
through moves, swap-removes, growth and `trim`; a tracked tag's `added` column alone; latest stamps raised by moves,
adds, store writes and a hand-written stamping loop throwing partway; tracking enabled at build and late; the
comparing `write` (an unchanged write, `-0.0f` over `0.0f`, another `NaN` payload, a `double`, an equal but distinct
reference); `Aspect` and `world.query` checks and group semantics; a run across the `int` wrap.

## Step 2: processor (`ecs-processor`)

- **Reading**: `AspectReader` reads `@Changed`/`@Added` on system methods and `Query` parameters (`AnnotationReader
  .types`), adds their components to `all`, and keeps the two lists in `AspectModel`.
- **Checks**, each with its compile-error test, reported on the annotation (`attribute("value")` for a listed class):
  a class that is not a `@Component`; an empty `value`; `@Changed` naming a tag; a listed component excluded by
  `@Without` or an aspect annotation (Milestone 3's impossible-aspect check, extended); a listed component that is also
  a `@Nullable` parameter; `@Changed`/`@Added` on a method that is not a system (a placement step like Milestone 4's
  for `@Interval`, through `annotations()`), or on a parameter other than a `Query` of a system; a `@Changed`
  provider (Milestone 6's rule, kept as a regression test).
- **Generation**: the `$C$$Impl` and `$C$$Store` additions; `withChanges` in the contribution; the six-array
  `context.query` for a filtered `Query` parameter (the four-array one otherwise); `begin()`, the store stamps, the
  windowed `Queries.begin` and the loop bodies as in the contract.
- **Tests**: the milestone's processor tests, the runtime types in the stubs; the read-only unfiltered system's
  generated source compared to Milestone 6's; both bodies for an unfiltered writer; the stamping body alone for a
  filtered system; the catch present only with accessor members; an interval system calling `begin()` after its
  accumulator check; each writable `Store` parameter stamped after `begin()`, none for `@Read` stores; member kinds
  (eight primitives, enum, reference) in both shapes and a component mixing field and accessor members, compiled
  under `-Xlint:all -Werror`.

## Step 3: end to end (`ecs-tests`)

Every end-to-end test of the milestone, in `be.imgn.ecs.tests.changes`, with the milestone's `HealthBars`,
`Broadphase`, `Hunting`, `HealthBar`, `Body`, `Prey` and `Hunter` (a package of their own: `ecs-tests` already has a
`components.Body` of another meaning), `Health` and both shapes of a written component; the failure, own-tick,
activation and interval cases use Milestones 2, 4 and 5's means; provided values never stamped; the change-filtered
`Query` parameter and `world.query` passes. `ZeroAllocationTest` extended with the milestone's workload, exactly 0
bytes.

## Step 4: benchmarks (`ecs-benchmarks`)

- **`ChangeDetectionBenchmark`**, single-shape in both shapes, with the milestone's cases, baselines and thresholds,
  and its allocation test in `src/test` (exactly 0 bytes per thread). The report tool learns the ratios, the
  `changedNone` speed-up and the untracked-`move` ratio. The clamp pass's time over 1M rows with two tracked
  components is measured by a single-shot method and reported.
- **Non-regression**: `IterationBenchmark`, `GroupOverheadBenchmark`, `CursorScanBenchmark` and `CommandsBenchmark`
  on the build before this milestone and after, same machine and settings: after / before ≥ 0.95 (generated loops,
  cursors and the flush all change).
- Results go to `docs/benchmarks/milestone-7.md`.

## Step 5: records

- `docs/benchmarks/milestone-7.md`, `docs/PROGRESS.md`.
- [DECISIONS.md](../DECISIONS.md) lines and an amendment to [change-detection](../decisions/change-detection.md) for
  the decisions below it does not cover.
- The milestone's API sketch amended where the code differs.

## Decisions taken by this plan

1. **Stamp columns are indexed by component id** in the `Columns` holder (two `int[][]`, `null` while a table tracks
   nothing): one array load per table in generated code, no per-table map, and growth already rebuilds the holder.
2. **The counter lives in `StoreSupport`**, concrete and final: a package-private abstract method could not be
   implemented by the engine's `StoreSupportImpl` in another package, and generated stores and systems already hold
   the `StoreSupport`.
3. **Comparison lives in `$C$$Impl`**, per member, since a component may mix field and accessor members:
   `$snapshot` before the call, `$storeChanged` after it, `$accessorsChanged` in the catch, `$copyInChanged` for
   stores.
4. **The catch is generated only when a written component has accessor members**: a field member's write-back for
   the throwing row never ran, so it has nothing to stamp.
5. **`begin()` comes right after the interval prelude**, before store stamps, value reads and `Queries.begin`, so
   every later step can use the start and a failed value read (Milestone 6's ISE) still counts as a start.
6. **Stores learn whether they are owned through `Store.owned()`**, so the generated `write` picks the carried start
   or the world's counter with one test, only when it stamps.
7. **The clamp lives in `WorldImpl`**, which knows every table and every `world.query` state; the engine hands it the
   systems at build.
8. **Unfiltered cursors keep their path**: filtering costs a branch only in filtered cursors.
9. **The end-to-end types live in `be.imgn.ecs.tests.changes`.**
10. **`m7-runtime` merges first**, and `m7-processor` merges `ecs-design` in before its final verify.

## Exit

- `./mvnw clean verify` passes from a local repository holding no `be.imgn.ecs` artifact.
- Every test the milestone lists passes; every processor check has its compile-error test.
- Every allocation test reads exactly 0 bytes.
- Every benchmark meets its threshold, and the non-regression ratios hold.
- An implementation review by a separate agent, its blockers and majors fixed.

## Runtime notes for the processor

What `m7-runtime` built, which the generated code follows exactly:

- **`GeneratedSystem`**: `protected final int begin()` and `protected final int since()` as in the contract; the
  engine calls `attach(StoreSupport)` on every system at build, so `begin()` throws `IllegalStateException` only on
  a system no engine built. `clampStart(int)` is engine-only.
- **`SystemInfo.withChanges(String[] changed, String[] added)`** keeps the aspect, and `withAspect` keeps the change
  lists, so either order works; chain `withChanges` right after `withAspect`, only when a list is non-empty.
  `changed()`/`added()` return the lists. The engine tracks every component of both lists at build.
- **`EngineContext.query(member, all, none, any, changed, added)`**: `all` must already hold the filters'
  components (the implied `@With`). The `changed` list is one OR group and the `added` list another, ANDed; the
  engine tracks their components at build. A parameter without filters keeps the four-array `query`.
- **`Queries.begin(query, since, start)`** for a filtered `Query` parameter, after `begin()`; `reset` and `end`
  unchanged.
- **`Table`**: `int @Nullable [] changedStamps(int)`, `int @Nullable [] addedStamps(int)` (read through the
  current `Columns` holder: one load of the holder, one of the outer array, `null` while the table tracks nothing),
  `int latestStamp(int)`, `void raiseLatestStamp(int, int)` (call it only for a component the table tracks: for any
  other, the value it writes is never read), plus `tracks(int)` and `tracksAny()`.
- **`Stamps.newer(int, int)`** and **`Stamps.within(int, int, int)`** as in the contract.
- **`Store.owned()`** is `protected final`; a generated `write` reads `support().counter()` (public, final) when the
  store has no owner.
- **Reference members** are compared with `==` in generated code. Error Prone flags `==` on a type overriding
  `equals` (`ReferenceEquality`), but the parent runs it with `-XepDisableWarningsInGeneratedCode` and excludes
  `target/generated-sources`, so generated code may use it; a hand-written copy (the `ecs` test components) cannot,
  even through casts or a generic helper.
- **The counter** is a plain `int` in `StoreSupport` (only the loop thread advances it; Milestone 11 makes it atomic
  once workers exist), advanced through `protected final int advance()`: `GeneratedSystem` reaches it in its package
  and the engine's `StoreSupportImpl` as a subclass, so no access bridge was needed.
- **Unchanged generated code** keeps passing: no generated code calls the new members yet; the hand-written stores
  and impls of the `ecs` tests show the generated shapes (`$snapshot`, `$storeChanged`, `$accessorsChanged`,
  `$copyInChanged`, `stamp(int)` and the comparing `write`).
