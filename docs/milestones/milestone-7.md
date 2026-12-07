# Milestone 7: Change detection

## Scope

- **`@Changed` and `@Added`** (vision §7.7, §7.4): annotations of `be.imgn.ecs` taking `Class<?>[] value()`, legal on
  system methods and on `Query` parameters, not `@Repeatable`. Each implies `@With` for the components it lists and
  counts as a read of them in the system's declared access (§7.11; recorded here, consumed by the graph of Milestone
  11). Within one annotation, an entity passes when any listed component changed (or was added), like `@WithAny`: the
  common need is "recompute when any input changed", which a single filter could not express otherwise, whereas "all
  of them changed since my last run" depends on when unrelated writers happened to run. `@Changed` and `@Added` on the
  same element both apply (AND), as aspect annotations combine. `@Added` is legal on tags; `@Changed` on a tag is a
  compile error (a tag has no value that can change).
- **Tracked components and stamp columns** (§6, §7.7 *Stamps*, *Cost*): a tracked data component has two `int[]`
  columns per table, `changed` and `added`; a tracked tag has only `added` (its `changed` could never be read). One
  stamp per row, moved with the row by the same per-cell copies as field columns (`Table.moveRow`, `swapRemove`),
  grown with the table and shrunk by `World.trim()`. A component is tracked when a system or a `Query` parameter
  observes it (from engine build), or when a query built by `world.query` observes it (from the build). Enabling
  tracking allocates the stamp columns in every existing table holding the component, filled with the current counter
  (tables a host's `@PostConstruct` populated before engine build included), and every later table holding it gets
  them. Stamp columns live in the table's `Columns` holder (Milestone 3) with the field columns: adding them to an
  existing table, like growth and `trim`, builds a new holder, and `changedStamps`/`addedStamps` read through it.
- **The change counter** (§7.7 *Counter*): an `int` of the world, advanced by an atomic increment-and-get (so Milestone
  11 needs no change here) when a system starts, at every flush (end of a group tick, `@Flush`, end of a system's own
  tick, `world.commands()` at the last cursor close), at the end of every tick, completed or failed, once per
  `world.query` build and twice per pass (below). A flush advances it before applying its first operation, so what the
  flush applies is newer than the start of every system that ran before it. A tick that fails (Milestone 2's failure
  semantics) still makes its end-of-tick advance: the failure path advances the counter once, after resetting the
  in-tick state and before rethrowing, so a change made after the failed tick never carries the start of a system that
  ran in it (which that system's next window, `since < stamp`, would exclude). An own tick of an inactive system
  (Milestone 5: "without effect", after the tick checks) returns before the clamp check, the flush and the end-of-tick
  advance: it takes no start and records nothing, so it has nothing to separate.
- **A system's start** (§7.7 *Seeing changes*, §3.2 interval rule): the generated `run` calls `begin()` once it knows
  it runs, after the interval check of Milestone 4: `begin()` makes the previous start the system's `since`, advances
  the counter and records the new value as its start. An inactive system is never run and an interval system that does
  not fire returns before `begin()`, so both keep their last start and later see everything since it. Systems that
  neither write components (parameters or writable stores) nor filter by change do not call `begin()`: their start
  could not be observed. `begin()` may be called from a worker thread: Milestone 11's `openNode` calls it for a
  `@Parallel` system on the thread starting the node.
- **Seeing changes** (§7.7): a system sees rows whose stamp lies in its window, `since < stamp < start`, compared with
  wrap-around arithmetic as one unsigned comparison (`Stamps.within`). It never sees its own writes, which carry its
  start, in this run or the next. A system that has never run has `since = start - (2^31 - 1)`, older than any stamp
  the clamp allows, so its first run sees every existing row as changed and added.
- **Who stamps** (§7.7 *Who stamps*, §4.3):
  - the stamping loop body writes back a tracked writable component through its `$C$$Impl`'s `$storeChanged()`, which
    compares each member's bits (`Float.floatToRawIntBits`, `Double.doubleToRawLongBits`, `==` for the other
    primitives, identity for references and enums) and returns whether any differed: a field member compares the
    loaded field with its cell, then stores it; an accessor member, whose setter writes the cell directly, compares the
    cell with the value `$snapshot()` saved before the call, so setters never stamp and the comparison runs once per
    row, after the call. The loop then stamps `changed` with the system's start;
  - the generated `$C$$Store.write` applies the same comparison (the `$C$$Impl`'s static `$copyInChanged`) when the
    entity's table tracks `C`, and stamps the
    value the store carries. A store handed to a system carries its start: the generated `run` calls the store's
    `stamp(int)` right after `begin()` (one field store per writable `Store` parameter per run; a `@Read` store never
    stamps, and a system whose only stores are `@Read` and that has no change filter calls neither `begin()` nor
    `stamp`). `stamp` is a member of the generated `$C$$Store` only, not of `Store<C>`, so user code cannot reach it
    without naming a generated type. Such a store writes only during its owner's run (Milestone 2, scope item 6:
    `write` outside it throws `IllegalStateException` at its one flag check, before comparing or stamping), so every
    start it stamps is its owner's current one, newer than the start of every system that ran before that run; a
    store kept by its host can never stamp an old start between ticks or in a later system. A world-owned store
    (Milestone 2: no owner, `world.store`), the one code between ticks writes through, reads the world's current
    counter (`StoreSupport.counter()`) instead;
  - adds (`Commands` at a flush, `world.add`, the immediate `Store.add` between ticks) stamp `added`, and `changed`
    for data components, with the current counter; adding a data component the entity already has (the overwrite of
    Milestone 2) stamps `changed` only, unconditionally, since the flush copies columns without comparing them;
    re-adding a present tag is a no-op and stamps nothing.
- **Latest stamp per table** (§4.3): per tracked component, one value never lower than any of its row stamps in the
  table (`changed` ≥ `added` for each row, so one value bounds both columns), raised with a wrap-aware `max` by row
  moves into the table, adds and `Store` writes, and by generated loops once per table from a local flag, in a
  `finally`, so the rows written before a throwing user call are covered too. When a tracked writable component has
  accessor members, a generated `catch` also compares and stamps the current row before rethrowing, since accessor
  writes made before the throw persist (a field member's write-back never ran for that row). Annotations combine
  with AND, so a system skips a table when, for some `@Changed`/`@Added` annotation, no listed component's latest
  stamp is newer than its `since`.
- **Two loop bodies** (§4.1, §8.4): whether a component is tracked is decided at run time (by systems of other
  modules at engine build, §7.18, or by a later `world.query`), so the processor cannot know it. It emits only the
  stamp-free body for a system without writable components and without change filters, identical to Milestone 6's
  loop; both bodies for an unfiltered system with a writable component, `run` choosing per table whether any writable
  component has stamp columns there; and only the stamping body for a system with a change filter (its filtered
  components are tracked in every table it matches). Inside the stamping body, whether each writable component is
  tracked is a per-table local. Each body is a private per-table method, so `run` stays small for C2.
- **Wrap-around and clamp** (§7.7 *Wrap-around*): at the start of a tick (of a group or of one system: after every tick
  check has passed and before the first system runs, so never mid-tick) and at the start of a `world.query` pass, when
  the counter has advanced 2^30 steps since the last clamp, one allocation-free pass sets every stamp and latest stamp
  older than 2^29 steps to F = `counter - 2^29`, and every system and query last start older than that to F - 1.
  Never-run systems are left alone. Checking at pass starts bounds a world driven only between ticks here, where only
  `world.query` builds and passes and the `world.commands()` flush at a cursor's close advance the counter outside
  ticks. Milestone 8 extends the clamp to observers' last starts (through the same `attach` and `clampStart` hooks) and
  adds a check at the start of each between-ticks round, since observers advance the counter there. Edge behaviour, for
  a system or query idle more than 2^29 advances: a change is never missed, but one it already saw may be seen once more
  (every clamped stamp lies in its next window). Clamping starts and stamps to the same value would do the opposite and
  lose a change made after the last start.
- **Queries** (§7.5, §7.7): `@Changed`/`@Added` on a `Query` parameter use the system's window, so `count()`,
  `contains()` and cursors agree within a run. The `Aspect` builder of Milestone 3 gains `changed(...)` and
  `added(...)`: each call adds one group, OR within it and AND across calls, as the annotations combine (so
  `changed(A).changed(B)` requires both, `changed(A, B)` either); like the annotations they imply `with` and count as
  requirements for Milestone 3's "no requirement" check, so `Aspect.with().changed(Health.class)` is valid. A query from
  `world.query` keeps its own last start. Building it takes the current counter value C as its last start (new stamp
  columns are filled with C) and advances the counter once, so a write made before the first pass stamps a newer value.
  Opening a cursor while none of the query's cursors is open starts a pass: the pass takes a fresh value P, advances the
  counter once more (writes made during the pass stamp values after P), and its window is `lastStart < stamp < P`; P
  becomes the last start. A write made during a pass is therefore not seen by that pass (ahead of the cursor or not) and
  is seen exactly once by the next. Outside a pass, `count()` and `contains()` answer what a pass started now would see.
- **Cost of filtered `count()` and `contains()`**: `contains` is O(1) (entity record, row, one stamp compare);
  `count()` is O(rows) over the tables not skipped by latest stamps, not O(tables) as without a filter.
- **Runtime checks**: `Aspect.changed()`/`added()` with no argument throw `IllegalArgumentException`; `world.query`
  throws it for a non-component in `changed`/`added`, a tag in `changed`, and a component both in
  `changed`/`added` and `without` (the impossible aspect of Milestone 3).
- Processor checks (see *Test requirements*); `ChangeDetectionBenchmark`; the exact zero-allocation test extended.

## Non-goals

- Observers: `@Changed`/`@Added` on observer methods, observer write-backs and stores, and the start of observer
  batches: Milestone 8.
- Re-targeting a relationship (an overwriting add, stamped by the rule above): Milestone 9 applies it.
- Stamps of spawned rows: Milestone 10. Latest stamps raised by snapshot loads: Milestone 12.
- Per-worker instances carrying the start of a `@Parallel` system (their stores are all `@Read`) and latest stamps
  raised once per chunk: Milestone 11 (the counter is already atomic).
- Per-field tracking, and tracking of provided values (§7.19): not provided. AND across several components of one
  annotation: not provided (see *Scope*).

## Modules

- `ecs-processor`: reads `@Changed`/`@Added` (methods and `Query` parameters) into the aspect and the declared
  access; extends the impossible-aspect check; generates `$snapshot()`, `$storeChanged()`, `$accessorsChanged()` and
  the static `$copyInChanged` of each data `$C$$Impl`, the comparing `write` and the `stamp` member of each typed
  store, the `begin()`, `stamp` and windowed `Queries.begin` calls in `run`, and the loop bodies by the rule above;
  adds the checks below.
- `ecs`: the annotations; the counter, stamp columns, latest stamps, tracking set and clamp in the world's internal
  storage; `begin()`/`since()` in `GeneratedSystem`; `Aspect.changed`/`added`; change filters and passes in `Query`;
  the SPI additions below.
- `ecs-tests`: end-to-end change-detection tests; the exact zero-allocation test extended.
- `ecs-benchmarks`: `ChangeDetectionBenchmark` with both baselines.
- `ecs-testing`: unchanged. No POM changes.

## API sketch

```java
package be.imgn.ecs;

@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface Changed {
    Class<?>[] value();      // entities for which any of these changed since the system last started
}

@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface Added {
    Class<?>[] value();      // entities that gained any of these since the system last started
}

public final class Aspect {  // Milestone 3, extended; IAE when called with no argument
    public Aspect changed(Class<?>... components);   // one group per call: OR within, AND across calls
    public Aspect added(Class<?>... components);     // likewise; both imply with() and count as requirements
}
```

SPI additions (`be.imgn.ecs.spi`, for generated code only):

```java
public final class Stamps {
    public static boolean newer(int stamp, int since) { return stamp - since > 0; }        // table skips
    public static boolean within(int stamp, int since, int until) {                         // since < stamp < until
        return Integer.compareUnsigned(stamp - since - 1, until - since - 1) < 0;
    }
}

// Table (Milestone 1) gains:
public int[] changedStamps(int componentId);      // null where the component is not tracked, and for tags
public int[] addedStamps(int componentId);        // null where the component is not tracked
public int latestStamp(int componentId);
public void raiseLatestStamp(int componentId, int stamp);

// StoreSupport (Milestone 2, one per world) gains:
public final int counter();                       // the current counter: a world-owned store's write stamps it
final int advance();                              // package-private: increment-and-get, for begin(); the counter
                                                  // lives in StoreSupport itself, the engine reaching it through
                                                  // its internal access bridge

// GeneratedSystem (Milestones 1 and 5) gains:
protected final int begin();                      // since := last start; advance; record and return the start
protected final int since();                      // valid after begin(): the last start, or the first-run threshold
public final void attach(StoreSupport stores);    // engine only, at build (as addTable): the world's counter
public final void clampStart(int floor);          // engine only, by the clamp: an older last start becomes floor;
                                                  // a never-run system is left alone
                                                  // (Milestone 8 gives GeneratedObserver attach and clampStart too)

// SystemInfo (Milestones 1 to 5) gains, from constants of the generated class (binary names; engine build enables
// tracking for every component they list), set through a copy chained like Milestones 3–4's `with...` copies:
public SystemInfo withChanges(String[] changed, String[] added);
public List<String> changed();                    // the method's @Changed list (OR), empty when absent
public List<String> added();                      // its @Added list, likewise; the two lists AND

public interface EngineContext {                  // Milestones 1 to 6, plus: a Query parameter with change filters
    Query query(MemberInfo member, String[] all, String[] none, String[] any, String[] changed, String[] added);
}
public final class Queries {                      // Milestone 3, plus:
    public static void begin(Query query, int since, int start);   // once per run, for a filtered Query parameter:
                                                                   // the member's window; reset and end unchanged
}

// Generated, per data component, on $Position$$Impl (Milestone 1's flyweight):
public void $snapshot();             // accessor members: save the row's cells; empty for a component of fields only
public boolean $storeChanged();      // field members: compare with the cells, then store; accessor members: compare
                                     // the cells with the snapshot; true when any member's bits differ
public boolean $accessorsChanged();  // accessor members only, for the catch; false for a component of fields only
static boolean $copyInChanged(Position value, Table table, int first, int row);   // compare, copy, any differed
// $Position$$Store:  public void stamp(int start);   // called by generated run() only; not on Store<C>
```

A `@Changed`/`@Added` `Query` parameter is created through the six-array `query` (the parameter's `@Changed` and
`@Added` lists, empty when absent). Its generated system calls the windowed `Queries.begin(query, since(), start)` once
per run, after `begin()` and before the loop, in place of Milestone 3's `begin(query)`; Milestone 3's `Queries.reset`
after each user call and `Queries.end` once in a `finally` are unchanged. The window is fixed for the run, so `count()`,
`contains()` and cursors use the system's window for the whole run. Milestone 8 hands an observer's filtered `Query`
parameters the batch's window the same way.

Generated `run` of `Movement.move(Position position, @Read Velocity velocity, @Delta float delta)`, both components
accessor interfaces (both bodies, since it writes `Position`; simplified):

```java
public void run(float delta) {
    int start = begin();                          // after the accumulator check for an interval system
                                                  // (each writable Store parameter would be stamped here)
    for (int t = 0, count = tableCount; t < count; t++) {
        var table = tables[t];
        int n = table.size();
        if (n == 0) { continue; }
        if (table.changedStamps(id0) != null) { runStamping(table, delta, start); continue; }
        ...                                       // Milestone 6's loop over the table, inline
    }
}

private void runStamping(Table table, float delta, int start) {
    int n = table.size();
    c0.$attach(table, table.column(id0));         // Position, written
    c1.$attach(table, table.column(id1));         // Velocity, @Read
    int[] changed0 = table.changedStamps(id0);
    boolean touched = false;
    int row = 0;
    try {
        for (; row < n; row++) {
            c0.$row(row);
            c1.$row(row);
            c0.$load();
            c1.$load();
            c0.$snapshot();
            host.move(c0, c1, delta);
            if (c0.$storeChanged()) {
                changed0[row] = start;
                touched = true;
            }
        }
    } catch (Throwable failure) {                 // accessor writes made before the throw persist
        if (c0.$accessorsChanged()) {
            changed0[row] = start;
            touched = true;
        }
        throw failure;
    } finally {                                   // rows already stamped stay visible
        if (touched) { table.raiseLatestStamp(id0, start); }
    }
}
```

A `@Changed(Health.class)` system starts each table with `if (!Stamps.newer(table.latestStamp(healthId), since))
continue;` and each row with a `Stamps.within(healthChanged[row], since, start)` test (its operands hoisted into
locals per run), before placing the `$C$$Impl` instances on the row.

### As built

Where the code differs from the sketch above ([plan](../plans/milestone-7.md), its runtime notes):

- `Aspect.changed(...)` and `added(...)` add one group per call (OR within, AND across), read by `changedGroups()`
  and `addedGroups()`; `Store.owned()` is `protected final`.
- The counter lives in `StoreSupport` (`counter()`, `protected final int advance()`); `GeneratedSystem` gains
  `begin()`, `since()`, engine-only `attach` and `clampStart`; `SystemInfo.withChanges(changed, added)`; a six-array
  `EngineContext.query`; `Queries.begin(query, since, start)`; `Stamps.newer` and `Stamps.within`; `Table`'s
  `changedStamps`, `addedStamps`, `latestStamp`, `raiseLatestStamp`, `tracks`, `tracksAny`.
- Generated writers run an untracked table with Milestone 6's loop, inline in `run` with accessor components only and
  in `runPlain` with a field member, and hand a tracked one to `runStamping`; filtered systems read their filter
  stamp arrays once per table as non-null locals (`Objects.requireNonNull`), filter-only components get constructor
  ids; `$copyInChanged` reads every member before writing any cell.
- The clamp is also checked before a filtered `world.query` build and before `world.commands()` applies at the last
  cursor close.
- A run that removes and re-adds a component stamps a fresh add ([change-detection](../decisions/change-detection.md)).
- The end-to-end types live in `be.imgn.ecs.tests.changes`, in groups of their own.

## Usage examples

Types used below, beyond the earlier milestones' (`SpatialGrid` and `hud` are plain user objects):

```java
@Component public class HealthBar { public float width; }
@Component public class Body { public float radius; }                 // a data component: insert reads radius
@Component public interface Prey {}                                    // a tag: no stored member

@Component
public class Hunter {                                                  // the nearest prey considered so far
    public long prey;                                                  // a handle in a plain long, as Target's
    public float distance = Float.MAX_VALUE;

    public void consider(long entity, Position self, Position other) { ... }   // keeps the nearer one
}
```

A system that reacts only to changed values, whatever the rate at which its group is ticked:

```java
public final class HealthBars {
    @Render
    @Changed(Health.class)
    void refresh(@Read Health health, HealthBar bar) {
        bar.width = health.points * 0.5f;     // entities whose Health changed since refresh last ran
    }
}
```

A system that reacts to new components (tags included):

```java
public final class Broadphase {
    private final SpatialGrid grid;

    @Inject
    public Broadphase(SpatialGrid grid) {
        this.grid = grid;
    }

    @Update
    @Added(Body.class)
    void insert(@Read Body body, @Read Position position, @EntityId long entity) {
        grid.insert(entity, position.x(), position.y(), body.radius);
    }

    @PostUpdate
    @Changed(Position.class)
    @With(Body.class)
    void move(@Read Position position, @EntityId long entity) {
        grid.move(entity, position.x(), position.y());
    }
}
```

A change filter on a `Query` parameter:

```java
public final class Hunting {
    private final Position other;

    @Inject
    public Hunting(World world) {
        other = world.newValue(Position.class);   // a detached value: Position is an accessor interface
    }

    @Update
    void retarget(Hunter hunter, @Read Position position,
                  @With(Prey.class) @Changed(Position.class) Query movedPrey, @Read Store<Position> positions) {
        for (var cursor = movedPrey.cursor(); cursor.next(); ) {     // prey that moved since retarget last started
            positions.read(cursor, other);
            hunter.consider(cursor.entity(), position, other);
        }
    }
}
```

Loop code reading changes between ticks, one pass per frame:

```java
var hurt = world.query(Aspect.with(Enemy.class).changed(Health.class));   // built once: tracks Health from here on
var healths = world.store(Health.class);
var health = new Health();

while (running) {
    update.tick(updateDelta);
    for (var cursor = hurt.cursor(); cursor.next(); ) {    // a pass: Health changed since the previous pass
        healths.read(cursor, health);
        hud.flash(cursor.entity(), health.points);
    }
    render.tick(renderDelta);
}
```

## Dependencies

- Milestone 1: `$C$$Impl` (`$attach`, `$row`, `$load`, `$store`) and the descriptors' value copy, tables and their
  row moves, generated system classes and their loop, the per-entity benchmark and its baselines, the exact
  zero-allocation test.
- Milestone 2: `Commands` and flushes (where the counter advances and adds stamp), the overwrite rule, typed stores
  with their owner (none for a world-owned store) and its write check, `world.store`, immediate store adds,
  `World.trim()`.
- Milestone 3: aspects and the impossible-aspect check (extended by the implied `@With`), `Query` parameters,
  `world.query`, `Aspect`, cursors and pools, `world.commands()`.
- Milestone 4: no-entity and interval systems (the accumulator check precedes `begin()`), `@Flush`.
- Milestone 5: a system's own tick (advances the counter at its end), inactive systems (never run), the
  `GeneratedSystem` shape with its host.
- Milestone 6: none beyond keeping values untracked; its loop is the stamp-free body.

## Prerequisites from gaia and inject

Relies on published gaia-processing 0.2.0: `AnnotationReader.types(String)` for the `Class<?>[]` elements,
`Diagnostics` reports on elements, annotations and attributes, the `source` model for the second loop body. Nothing
from inject beyond Milestone 1. Missing: none.

## Test requirements

Processor tests (gaia-processing-testing, annotations declared in the test sources, no other system in the
compilation):

- a read-only system without change filters compiles to the stamp-free body only and no `begin()` call, its class
  identical to Milestone 6's; an unfiltered system with a writable component to both bodies; a `@Changed` system to
  the stamping body only; an interval system calls `begin()` after its accumulator check; each writable `Store`
  parameter is stamped after `begin()`; a system whose only `Store` parameters are `@Read` and that has no change
  filter has no `begin()` and no `stamp` call; a `@Changed`/`@Added` `Query` parameter is created through the
  six-array `query` with its lists and begun once per run with `Queries.begin(query, since(), start)` after
  `begin()`, with `Queries.reset` after each user call and `Queries.end` once in a `finally`, even in a system that
  writes nothing;
- `$snapshot`, `$storeChanged`, `$accessorsChanged`, `$copyInChanged` and the comparing `Store.write` are generated
  for every member kind (the eight primitives, enums, references), in both shapes and for a component mixing field
  and accessor members; all output compiles without warnings;
- compile errors, each with its message on the offending element or attribute: `@Changed`/`@Added` naming a class
  that is not a `@Component`; an empty `value`; `@Changed` naming a tag; a component listed in `@Changed`/`@Added`
  and excluded by `@Without` or an aspect annotation (impossible aspect); a component listed in `@Changed`/`@Added`
  that is also a `@Nullable` parameter; `@Changed`/`@Added` on a method that is neither a system nor (from Milestone
  8) an observer, or on a parameter other than `Query`; a `@Changed` provider (it becomes per-entity, rejected by
  the Milestone 6 rule, kept as a regression test).

Runtime unit tests (`ecs`, internal seams allowed):

- `Stamps.newer` and `Stamps.within` across the `int` overflow; every counter advance point, a flush advancing before
  its first operation; `begin()` and the first-run threshold;
- the clamp: with the counter seeded just before the 2^30 boundary, stamps and latest stamps are clamped to F,
  system starts and query last starts to F - 1, never-run systems untouched, the pass allocates nothing (thread
  allocated bytes); a world driven only by `world.query` passes and `world.store` writes clamps too; edge behaviour:
  a system and a query idle more than 2^29 advances, with a row changed after their last start and both older than
  2^29 at the clamp, see that change on their next run or pass (never missed), and a row changed before their last
  start is seen once more; the clamp runs only once every tick check has passed: a rejected `tick` call (from a
  running system, or with a between-ticks cursor open, with the counter past the clamp threshold) leaves stamps and
  last starts unchanged, and the next accepted tick clamps (Milestone 8 adds the call from an observer to this test);
- a failed tick advances the counter once on its failure path, before the throwable reaches the caller; an own tick
  of an inactive system, with the counter past the clamp threshold, leaves the counter, stamps and last starts
  unchanged;
- stamp columns moved with rows and swap-removed; `World.trim()` shrinks them and keeps them aligned with the field
  columns; a tracked tag has an `added` column only; latest stamps raised by moves, adds and store writes, and by a
  stamping loop whose user method throws partway through a table (raised to its start for the rows already written);
- tracking enabled at engine build in tables populated before it, and late by `world.query` (columns filled with the
  current counter, the query sees only later changes);
- the generated `Store.write`: an unchanged write does not stamp; `-0.0f` over `0.0f`, a different `NaN` payload, a
  `double` change and a different reference with equal contents do;
- `Aspect.changed()`/`added()` with no argument, and `world.query` with `changed(Tag.class)`, a non-component, or a
  component both changed and excluded: `IllegalArgumentException`; `changed(A).changed(B)` matches only rows where
  both changed and `changed(A, B)` rows where either did; `world.query(Aspect.with().changed(Health.class))` is
  accepted (a requirement) and matches only entities with `Health`;
- an engine run across the `int` wrap with the counter seeded near `Integer.MAX_VALUE`.

End-to-end tests (`ecs-tests`):

- a writer and a `@Changed` reader in one group: a reader ordered after the writer sees the change in the same tick,
  one ordered before sees it in the next tick, each exactly once; a system never sees its own writes;
- a system `S` writing `Health` through its `Store<Health>` parameter and keeping the store in a host field, and a
  `@Changed(Health.class)` reader `R` ordered after it in the same group: `R` sees the write made during `S`'s run in
  the same tick, exactly once; the kept store's `write` afterwards (from `R`'s run, and between ticks) throws
  `IllegalStateException` and stamps nothing (the row's value and stamp unchanged), while the same write through
  `world.store` between ticks is seen by `R` on its next run; an immediate `add` of a tracked component through `S`'s
  kept store between ticks is seen by an `@Added`/`@Changed` system ordered after `S` on its next run;
- a write-back that leaves the bits unchanged does not stamp; `-0.0f` over `0.0f` and a different `NaN` payload do;
  in both shapes: an accessor write of the same bits does not stamp, and a system throwing after writing its current
  row through accessors stamps that row (through fields it does not, the write-back never having run);
- groups ticked at different rates or skipped: a `@Render` reader sees every `@Update` change since it last ran;
- changes between ticks (`world.store` writes, `world.add`, immediate `Store.add`) are seen by every observing system
  on its next run;
- `@Added` after a `@Flush` in the same tick and after the end-of-tick flush, including by the last system before
  each flush on its next run; an overwriting add stamps `changed`, not `added`; adding a tag satisfies
  `@Added(Tag.class)`, re-adding it stamps nothing;
- `@Changed` and `@Added` on one method (AND); several components in one annotation (OR); a table skipped through
  one stale annotation while another is fresh;
- a system's own tick, a deactivated then reactivated system, and an interval system that skips ticks each see all
  changes since their own last start; first runs see every existing row;
- a failed tick: a system with `@Added(Health.class)` (in a second case, `@Changed(Position.class)`) begins, then
  throws, as the last start of the tick; between ticks, `world.add` of `Health` (a `world.store` write of `Position`)
  to an entity it matches; on the next tick, which does not throw, the system sees that change exactly once;
- a writer of `Position` throwing partway through a single table, after changing some of its rows: a
  `@Changed(Position.class)` reader in another group, ticked afterwards, does not skip the table and sees exactly the
  rows changed before the throw;
- `world.query`: built, then a write between ticks, the first pass sees it; consecutive passes; a write ahead of the
  cursor during a pass is not seen by that pass and is seen exactly once by the next; `count()` and `contains()`
  consistent with the cursor within a pass and outside;
- a change-filtered `Query` parameter: its `count()`, `contains()` and cursor agree within a run, and exclude rows the
  system itself writes through a store during the run;
- provided values (Milestone 6) are never stamped: a provider changing its value every tick leaves the stamp
  columns, the latest stamps and every `@Changed` reader's results as they are without that provider.

## Acceptance criteria

### Functional

- `./mvnw verify` passes, including every test above; generated code compiles without warnings under the parent's
  `-Xlint:all -Werror`.
- The stamp-free body is identical to Milestone 6's loop, and the class of a read-only system without change filters
  is unchanged from Milestone 6 (checked by a processor test on the generated source).

### Performance

Harness rules and method names of Milestone 1 (vision §8.5): a single-shape benchmark has `accessor` /
`accessorBaseline` and `field` / `fieldBaseline`, its threshold applies to each shape, and `accessor` / `field` is
reported; both report the ratios to `idiomaticBaseline`. `ChangeDetectionBenchmark` in `ecs-benchmarks` is
single-shape, both shapes, each case's baselines hand-written over the same arrays in that shape and doing the same
comparisons and stamping by hand:

- `writeTracked`: 100k and 1M entities with `Position` and `Velocity`; `move` writes `Position`, tracked because a
  `@Changed(Position)` system exists in a group that is not ticked: ≥ 0.90.
- `changedSparse`: 1M entities over 64 tables (6 tags); a writer changes 1 % of the rows, spread evenly; the
  `@Changed(Position)` reader: ≥ 0.90. `addedSparse`: the same with 1 % of the rows gaining a tracked tag each tick
  (and losing it the next) and an `@Added` reader: ≥ 0.90.
- `changedClustered`: as above, the changed rows confined to 2 of the 64 tables; the reader, against baselines that
  skip tables too: ≥ 0.90.
- `changedQuery`: `changedSparse`'s workload read by a no-entity system iterating a `@Changed(Position)` `Query`
  parameter by cursor with `Store.read`: ≥ 0.90 of baselines doing the same stamp test and record lookups by hand;
  the same query's `count()` per tick: reported.
- `storeWriteTracked`: a no-entity system writing `Health` of 100k random entities per tick through a
  `Store<Health>`: ≥ 0.85.
- `changedNone`: with nothing changed since its last run, the `@Changed` reader's tick over 1M entities in 64 tables
  is at least 50 times faster than an unfiltered reader of the same entities, in each shape.
- `writeTracked` reaches at least 0.80 of the same `move` with `Position` untracked (the cost of tracking), in each
  shape, and the Milestone 1 per-entity iteration benchmark (stamp-free body plus one `begin()` per run) passes
  Milestone 1's non-regression rule against the build before this milestone.

Every case's workload allocates exactly 0 bytes over N ticks after warm-up, counted per thread as Milestone 1's
harness does ([benchmark-criteria](../decisions/benchmark-criteria.md)); JMH's `-prof gc` is not a criterion. The
exact zero-allocation test in `ecs-tests` is extended with stamping write-backs in both shapes, `@Changed`/`@Added`
systems and `Query` parameters, store writes through parameter stores in their owners' runs and through
`world.store` stores between ticks, adds and overwrites applied at flushes, and `world.query` passes, and still
measures exactly 0 bytes over N ticks. The clamp pass runs once every 2^30 counter advances, so it has no
throughput gate: it must allocate nothing (runtime unit test above), and its time for 1M rows with two tracked
components is reported.
