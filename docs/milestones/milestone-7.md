# Milestone 7: Change detection

## Scope

- **`@Changed` and `@Added`** (vision §7.7, §7.4): annotations of `be.imgn.ecs` taking `Class<?>[] value()`, legal on
  system methods and on `Query` parameters. Each implies `@With` for the components it lists and counts as a read of
  them in the system's declared access (§7.11; recorded here, consumed by the graph of Milestone 11). Within one
  annotation, an entity passes when any listed component changed (or was added); `@Changed` and `@Added` on the same
  element both apply, as aspect annotations combine. `@Added` is legal on tags; `@Changed` on a tag is a compile error
  (a tag has no value that can change).
- **Tracked components and stamp columns** (§6, §7.7 *Stamps*, *Cost*): a tracked component has two `int[]` columns
  per table, `changed` and `added`, one stamp per row, moved with the row by the same per-column `System.arraycopy` as
  field columns, grown with the table and shrunk by `World.trim()`. A component is tracked when a system or a `Query`
  parameter observes it (engine build), or when a query built by `world.query` observes it (when the query is built:
  stamp columns are allocated in every table holding the component and filled with the current counter, and every
  later table holding it gets them).
- **The change counter** (§7.7 *Counter*): an `int` of the world, advanced by an atomic increment-and-get (so
  Milestone 11 needs no change here) when a system starts (the value is the system's start), at every flush (end of
  a group tick, `@Flush`, end of a system's own tick), and at the end of every tick. An inactive system, and an
  interval system that does not fire, does not start and keeps its last start.
- **Seeing changes** (§7.7 *Seeing changes*): each system keeps its last start and sees rows whose stamp is newer
  (`stamp - since > 0`). A system that has never run compares against `start - (2^31 - 1)`, older than any stamp the
  clamp allows, so its first run sees every existing row as changed and added.
- **Who stamps** (§7.7 *Who stamps*, §4.3):
  - the stamping loop variant writes back a tracked writable component through a descriptor static that compares
    each field's bits (`Float.floatToRawIntBits`, `Double.doubleToRawLongBits`, identity for references and enums)
    and stamps `changed` with the system's start when any differ;
  - `Store.write` applies the same comparison and stamps the value the store carries: stores handed to a system carry
    its start (one field store per `Store` parameter at the beginning of each run), stores from `world.store` stamp
    the current counter;
  - adds (`Commands` at a flush, `world.add`, `Store.add` between ticks) stamp `added` and `changed` with the current
    counter; adding a component the entity already has (the overwrite of Milestone 2) stamps `changed` only, and
    unconditionally, since the flush copies columns without comparing them.
- **Latest stamp per table** (§4.3): per tracked component, a value never lower than any row stamp of the table,
  raised with a wrap-aware `max` by row moves into the table, adds and `Store` writes, and by generated loops once
  per table from a local flag. A system with change filters skips a table whose latest stamps for all its filter
  components are not newer than its last start.
- **Two loop bodies** (§4.1, §8.4): the stamp-free body for tables without stamp columns for the system's writable or
  filtered components, the stamping body otherwise; whether each writable component is tracked is a per-table local.
- **Wrap-around and clamp** (§7.7 *Wrap-around*): at the start of a tick (of a group or of one system), when the
  counter has advanced 2^30 steps since the last clamp, one allocation-free pass sets every stamp, latest stamp, system
  last start and query last start older than 2^29 steps to `counter - 2^29`. Never-run systems are left alone.
- **Queries** (§7.5, §7.7): `@Changed`/`@Added` on a `Query` parameter compare against the system's last start. The
  `Aspect` builder of Milestone 3 gains `changed(...)` and `added(...)`. A query from `world.query` keeps its own last
  start, per pass: opening a cursor while none of the query's cursors is open starts a pass, which takes a fresh
  counter value and advances the counter once more, so writes made during or after the pass are newer than its start.
  A pass sees rows stamped after the previous pass's start (after the query's build for the first one); `count()`,
  `contains()` and cursors agree within a pass, and outside a pass they answer what the next pass would see.
- Processor checks for the new annotations (see *Test requirements*); `ChangeDetectionBenchmark`; the exact
  zero-allocation test extended.

## Non-goals

- Observers: `@Changed`/`@Added` on observer methods, observer write-backs and stores, and the counter around
  observer batches: Milestone 8.
- Re-targeting a relationship (an overwriting add, stamped by the rule above): Milestone 9 applies it.
- Stamps of spawned rows: Milestone 10. Latest stamps raised by snapshot loads: Milestone 12.
- Per-worker stores carrying the start of a `@Parallel` system and latest stamps raised once per chunk: Milestone 11
  (the counter is already atomic).
- Per-field tracking, and tracking of provided values (§7.19): not provided.

## Modules

- `ecs-processor`: reads `@Changed`/`@Added` (methods and `Query` parameters) into the aspect and the declared
  access; extends the impossible-aspect check; generates the `storeChanged` static of each descriptor, the comparing
  `write` of each typed store, and the stamping loop body; adds the checks below.
- `ecs`: the annotations; the counter, stamp columns, latest stamps, tracking set and clamp in the world's internal
  storage; per-system last starts in the engine; `Aspect.changed`/`added`; change filters and passes in `Query`;
  the stamp carried by `Store`; the SPI additions below.
- `ecs-tests`: end-to-end change-detection tests; the exact zero-allocation test extended.
- `ecs-benchmarks`: `ChangeDetectionBenchmark` with both baselines.
- `ecs-testing`: unchanged. No POM changes.

## API sketch

```java
package be.imgn.ecs;

@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface Changed {
    Class<?>[] value();             // entities for which any of these changed since the system last started
}

@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface Added {
    Class<?>[] value();             // entities that gained any of these since the system last started
}

public final class Aspect {         // Milestone 3, extended
    public Aspect changed(Class<?>... components);
    public Aspect added(Class<?>... components);
}
```

SPI additions (`be.imgn.ecs.spi`, for generated code only):

```java
public final class Stamps {
    public static boolean newer(int stamp, int since) { return stamp - since > 0; }
}

// Table (Milestone 1) gains:
public int[] changedStamps(int component);          // null where the component is not tracked
public int[] addedStamps(int component);
public int latestStamp(int component);
public void raiseLatestStamp(int component, int stamp);

// GeneratedSystem (Milestone 1) gains, set by the engine before each run:
protected final int start();                         // this run's stamp
protected final int since();                         // the last start, or the first-run threshold

// Generated descriptor static, per component:
public static boolean storeChanged(Position p, float[] x, float[] y, int row);   // stores; true if any bits differ
```

Generated stamping body for `Movement.move` once another system observes `Position` (simplified):

```java
boolean touched = false;
int[] positionChanged = table.changedStamps(positionId);
for (int row = 0; row < n; row++) {
    $Position$$Component.load(position, px, py, row);
    $Velocity$$Component.load(velocity, vx, vy, row);
    host.move(position, velocity, delta);
    if ($Position$$Component.storeChanged(position, px, py, row)) {
        positionChanged[row] = start;
        touched = true;
    }
}
if (touched) { table.raiseLatestStamp(positionId, start); }
```

A `@Changed(Health.class)` system starts each table with
`if (!Stamps.newer(table.latestStamp(healthId), since)) continue;` and each row with
`if (!Stamps.newer(healthChanged[row], since)) continue;`, before loading any flyweight.

## Usage examples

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
        grid.insert(entity, position.x, position.y, body.radius);
    }

    @PostUpdate
    @Changed(Position.class)
    @With(Body.class)
    void move(@Read Position position, @EntityId long entity) {
        grid.move(entity, position.x, position.y);
    }
}
```

A change filter on a `Query` parameter:

```java
public final class Targeting {
    private final Position other = new Position();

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

- Milestone 1: descriptors and their `load`/`store` statics, tables and column moves, generated system classes and
  their loop, the per-entity benchmark and both baselines, the exact zero-allocation test.
- Milestone 2: `Commands` and flushes (where the counter advances and adds stamp), the overwrite rule, typed stores,
  `world.store`, `World.trim()`.
- Milestone 3: aspects and the impossible-aspect check (extended by the implied `@With`), `Query` parameters,
  `world.query`, `Aspect`, cursors and pools.
- Milestone 4: no-entity and interval systems (an interval system that does not fire does not start), `@Flush`.
- Milestone 5: a system's own tick (advances the counter at its end), inactive systems (no start).
- Milestone 6: none beyond keeping values untracked.

## Prerequisites from gaia and inject

Relies on published gaia-processing 0.1.2: `AnnotationReader.types(String)` for the `Class<?>[]` elements,
`Diagnostics` reports on elements, annotations and attributes, the `source` model for the second loop body. Nothing
from inject beyond Milestone 1. Missing: none.

## Test requirements

Processor tests (gaia-processing-testing, annotations declared in the test sources):

- a system writing a component another system observes compiles to exactly two loop bodies; `storeChanged` is
  generated for every field kind (the eight primitives, enums, references); all output compiles without warnings;
- compile errors, each with its message on the offending element or attribute: `@Changed`/`@Added` naming a class
  that is not a `@Component`; an empty `value`; `@Changed` naming a tag; a component listed in `@Changed`/`@Added`
  and excluded by `@Without` or an aspect annotation (impossible aspect); a component listed in `@Changed`/`@Added`
  that is also a `@Nullable` parameter; `@Changed`/`@Added` on a method that is neither a system nor (from Milestone
  8) an observer, or on a parameter other than `Query`; a `@Changed` provider (it becomes per-entity, rejected by
  the Milestone 6 rule, kept as a regression test).

Runtime unit tests (`ecs`, internal seams allowed):

- `Stamps.newer` across the `int` overflow; every counter advance point; the first-run threshold;
- the clamp: with the counter seeded just before the 2^30 boundary, stamps, latest stamps and last starts are
  clamped, never-run systems untouched, and the pass allocates nothing (thread allocated bytes);
- stamp columns moved with rows and swap-removed; latest stamps raised by moves, adds and store writes; tracking
  enabled late by `world.query` (columns filled with the current counter, the query sees only later changes);
- an engine run across the `int` wrap with the counter seeded near `Integer.MAX_VALUE`.

End-to-end tests (`ecs-tests`):

- a writer and a `@Changed` reader in one group: a reader ordered after the writer sees the change in the same tick,
  one ordered before sees it in the next tick, each exactly once; a system never sees its own writes;
- a write-back that leaves the bits unchanged does not stamp; `-0.0f` over `0.0f` and a different `NaN` payload do;
- groups ticked at different rates or skipped: a `@Render` reader sees every `@Update` change since it last ran;
- changes between ticks (`world.store` writes, `world.add`) are seen by every observing system on its next run;
- `@Added` after a `@Flush` in the same tick and after the end-of-tick flush; an overwriting add stamps `changed`,
  not `added`; adding a tag satisfies `@Added(Tag.class)`;
- a system's own tick, a deactivated then reactivated system, and an interval system that skips ticks each see all
  changes since their own last start; first runs see every existing row;
- `world.query` passes: consecutive passes, writes made during a pass seen by the next one, `count()` and
  `contains()` consistent with the cursor; a `Query` parameter with a change filter.

## Acceptance criteria

### Functional

- `./mvnw verify` passes, including every test above; generated code compiles without warnings under the parent's
  `-Xlint:all -Werror`.
- A system without change filters whose writable components are untracked generates the same loop as in Milestone 6
  (checked by a processor test on the generated source).

### Performance

`ChangeDetectionBenchmark` in `ecs-benchmarks`, each case with the flyweight-structured and the idiomatic hand-written
baselines over the same arrays (the flyweight baseline doing the same comparisons and stamping by hand):

- `writeTracked`: 100k and 1M entities with `Position` and `Velocity`; `move` writes `Position`, tracked because a
  `@Changed(Position)` system exists in a group that is not ticked: ≥ 0.90 of the flyweight baseline.
- `changedSparse`: 1M entities over 64 tables (6 tags); a writer changes 1 % of the rows, spread evenly; the
  `@Changed(Position)` reader: ≥ 0.90.
- `changedClustered`: as above, the changed rows confined to 2 of the 64 tables; the reader, against a baseline that
  skips tables too: ≥ 0.90.
- `storeWriteTracked`: a no-entity system writing `Health` of 100k random entities per tick through a
  `Store<Health>`: ≥ 0.85.
- `changedNone`: with nothing changed since its last run, the `@Changed` reader's tick over 1M entities in 64 tables
  is at least 50 times faster than an unfiltered reader of the same entities.
- `writeTracked` reaches at least 0.80 of the same `move` with `Position` untracked (the cost of tracking), and the
  Milestone 1 per-entity iteration benchmark keeps its ratio to the flyweight baseline within 2 % (stamp-free body).

The ratio to the idiomatic baseline is reported for every case. `gc.alloc.rate.norm` < 0.01 B/op per tick in steady
state for every case. The exact zero-allocation test in `ecs-tests` is extended with stamping write-backs,
`@Changed`/`@Added` systems and `Query` parameters, store writes in systems and between ticks, adds and overwrites
applied at flushes, and `world.query` passes, and still measures zero bytes over N ticks. The clamp pass runs once
every 2^30 counter advances, so it has no throughput gate: it must allocate nothing (runtime unit test above), and
its time for 1M rows with two tracked components is reported.
