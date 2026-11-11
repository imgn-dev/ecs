# Milestone 3: Aspects and queries

Systems filter the entities they run on with aspects, take optional components, and iterate other sets of entities
through queries; code between ticks queries the world with cursors that freeze its structure while open.

## Scope

1. **Aspect annotations** (§7.4, [aspect-annotation-name](../decisions/aspect-annotation-name.md)): `@With`,
   `@Without`, `@WithAny` and reusable annotations meta-annotated `@AspectAnnotation`, on system methods and on `Query`
   parameters. Component parameters (except `@Nullable` ones) join `all`; several sources of one kind are united;
   tags are allowed everywhere. An aspect has a requirement when its combined `all` or `any` is non-empty; a system
   with no component parameter whose aspect has a requirement is a per-entity system (§3.2 system kinds), which
   relaxes the "no component parameter" check (Milestone 1's, extended by Milestone 2) accordingly.
2. **Matching** (§6 matching, §7.4): each aspect becomes three bit sets of component ids at engine build (all, none,
   any); a table is tested once, when it is created or when the system or query is built. Engine build fails, naming
   the component and the system, when an aspect names a component whose descriptor is absent (as Milestone 1 does
   for parameters).
3. **Impossible and empty aspects** (§4.1): compile errors when an aspect can never match, when an aspect annotation
   has an empty array (or an `@AspectAnnotation` all of whose elements are empty), and when a system without component
   parameters or a `Query` parameter has no requirement; `world.query` rejects the same cases with IAE.
4. **Optional components** (§3.2 parameter table, §4.1): `@Nullable C` (jspecify) receives `null` on tables without `C`;
   presence is a per-table local, and the view is attached only where present; a system whose components are all
   `@Nullable` and that has no other requirement is a compile error, and so is `@Nullable C` with `C` in the aspect's
   `all` (a `C` in `any` is allowed). `@Nullable` on a tag stays Milestone 2's tag-parameter error (use `Store<Tag>`).
   Milestone 1's "`@Nullable` component" error is replaced by these rules.
5. **`Query` parameters** (§7.5): read-only, built at engine build from the parameter's aspect annotations; `count()`
   (sum of the matched tables' sizes), `contains(entity)` (O(1): handle decode, record lookup, a per-query `boolean`
   per table id grown at table creation), `cursor()`. Usable only during their system's run (ISE otherwise);
   `newCursor()` on them always throws ISE.
6. **`world.query(Aspect)`** (§7.5) between ticks: each call builds and registers a new query, kept for the world's
   lifetime (its matcher runs at every later table creation), so it is a setup operation whose result is kept and
   reused. `Aspect` has value `equals`/`hashCode` over its three component sets (Milestone 13's `ecs-testing` caches
   one query per aspect): set semantics, so argument order and duplicates are ignored. Using it during a tick throws.
7. **Cursors** (§7.5): a preallocated pool per query, depth set in `EngineConfig` (1–32), tracked by an `int` in-use
   bitmask, failing fast (ISE) beyond it. A pooled cursor returns when `next()` returns `false` or on `close()`,
   whichever comes first: the return is idempotent and counts once, and cursors may return in any order. A returned
   cursor is invalid until re-issued: `next()` returns `false`, `entity()` throws ISE, `close()` does nothing; using
   it after it was re-issued to another holder is a documented misuse. Generated code makes each `Query` parameter
   usable once before its system's loop and unusable once after it (in a `finally`), and resets its pool after every
   user call (one `int` store; from Milestone 11 the in-use bitmask lives in a padded internal object, still one store
   through a held reference). `newCursor()` gives dedicated cursors kept by code between ticks.
8. **Frozen structure between ticks** (§7.3, §7.5): while a cursor opened between ticks is open, `World.create`,
   `destroy`, `add`, `remove` and `trim` throw ISE, as do the immediate `add`/`remove` of world-owned stores; reads,
   `has`, `isAlive`, `entityCount`, writes through the views `get` returns (writable only on a `world.store` store: a
   parameter store hands out its read view outside its owner's run, Milestone 2), recording into `world.commands()`,
   `world.store`, `world.query` and `world.commands()` stay legal. `world.commands()` records changes, applied when the
   last open cursor closes; `tick` throws while such a cursor is open (§4.3), after the delta and running-tick checks
   (Milestone 5 fixes the order).
9. **`Store.get(cursor)`** (§7.5, [typed-stores](../decisions/typed-stores.md)): returns the store's view (as
   Milestone 2's `get(entity)` chooses it) on the cursor's current row, without an entity lookup. A table's column
   arrays live in an immutable holder (`Columns`), and every change of its arrays (growth, `World.trim()`, from
   Milestone 7 stamp columns added to an existing table) builds a new holder; Milestone 1's `Table` accessors read
   through it, so generated loops are unchanged. `ComponentView.attachView` becomes final in the SPI: it records the
   table's current holder in the view and calls the generated `attachColumns(Columns, int)`, so every attach, whatever
   made it (`get(entity)`, an add attaching to a new row or a buffer slot, a generated loop, Milestone 7's tracked
   view), updates that view's own record. `get(cursor)` picks the view as `get(entity)` does, and re-attaches it only
   when the view's recorded holder differs from the cursor's: one reference compare per call, whose key changes
   whenever the arrays do, across scans, flushes and `trim`, and whenever the view was attached elsewhere. On a tag
   store, `get(cursor)` returns the property-less view after the positioned and presence checks, with nothing to
   attach. While consecutive calls stay in one table, no call does a
   column lookup; calls alternating between cursors in different tables (the pairwise loop of §7.5) re-attach on each
   switch, which `QueryBenchmark` measures. A pairwise loop reads the properties it needs into locals, since both
   calls return the same view.

## Non-goals

- `@Changed`, `@Added` and change tracking enabled by queries: Milestone 7. Aspects on observers, and
  `world.commands()` throwing when called from an observer: Milestone 8.
- Retention checks on aspect annotations (§7.9): Milestone 4, with the other retention checks.
- Aspect and query components counting as reads for scheduling, per-worker pools and `Query` instances: Milestone 11.
- No-entity systems taking a `Query`: Milestone 4 (until then a system still needs a component parameter or, from
  this milestone, an aspect with a requirement). Milestone 4 narrows this milestone's "no component parameter and no
  requirement" error to systems whose aspect has exclusions only, using the definition of requirement of scope item 1.

## Modules

- **`ecs-processor`**: reads aspect annotations on methods and `Query` parameters (meta-annotation through
  `ProcessingContext.annotationsAnnotatedWith`), computes aspects, generates the `@Nullable` presence locals, the
  run flags and pool resets, records each aspect as binary names; the checks below.
- **`ecs`**: the annotations, `Aspect`, `Query`, `Cursor`, matching with bit sets, cursor pools, the open-cursor count
  and `world.commands()`, `Store.get(cursor)`, `EngineConfig.cursorPoolDepth`; `be.imgn.ecs.spi` gains the
  query and cursor access below, and `Table` keeps its column arrays in the `Columns` holder.
- **`ecs-tests`**, **`ecs-benchmarks`**: tests and benchmarks below. No POM change (`jspecify` is a dependency since
  Milestone 1).

## API sketch

```java
// be.imgn.ecs
@Target({METHOD, PARAMETER}) public @interface With { Class<?>[] value(); }
@Target({METHOD, PARAMETER}) public @interface Without { Class<?>[] value(); }
@Target({METHOD, PARAMETER}) public @interface WithAny { Class<?>[] value(); }
@Retention(CLASS) @Target(ANNOTATION_TYPE) public @interface AspectAnnotation {
    Class<?>[] with() default {}; Class<?>[] without() default {}; Class<?>[] withAny() default {};
}

public final class Aspect {                           // immutable; between ticks
    public static Aspect with(Class<?>... components);  // may be empty if withAny follows
    public Aspect without(Class<?>... components);    // IAE if empty
    public Aspect withAny(Class<?>... components);    // IAE if empty
    @Override public boolean equals(Object other);    // value equality over the three sets: order, duplicates ignored
    @Override public int hashCode();
    // Milestone 7 adds changed(...) and added(...), IAE when called with no argument
}

public final class Query {
    public int count();
    public boolean contains(long entity);             // false for a dead or stale handle; IAE if provisional
    public Cursor cursor();                           // pooled; ISE when the pool is exhausted
    public Cursor newCursor();                        // dedicated; allocates, for setup; ISE on a Query parameter
}                                                     // a Query parameter: ISE outside its system's run

public final class Cursor implements AutoCloseable {
    public boolean next();                            // false once returned to its pool
    public long entity();                             // ISE unless positioned on a row
    @Override public void close();                    // idempotent
}

public abstract class Store<C> {                      // Milestone 2 methods, plus:
    public abstract C get(Cursor cursor);            // the store's view on the cursor's row, valid as get(entity)'s
                                                     // (until the next call on this store or, between ticks, the
                                                     // next structural change, including the world.commands()
                                                     // flush when the last open cursor closes); ISE unless
                                                     // positioned; IAE if the row's table lacks C
}

public interface World {                              // Milestone 2 methods, plus:
    Query query(Aspect aspect);                       // a new query; IAE: non-component, impossible, no requirement
    Commands commands();                              // applied when the last open cursor closes
}

public final class EngineConfig {                     // plus:
    public EngineConfig cursorPoolDepth(int depth);   // a copy; default 4; IAE unless 1 ≤ depth ≤ 32
}

// be.imgn.ecs.spi (generated code only)
public final class Table {                            // Milestone 1's class, plus:
    public Columns columns();                         // the current holder; a new one whenever the arrays change
}
public abstract class ComponentView {                 // Milestone 1's class, now:
    public final void attachView(Table table, int column);  // records table.columns(), then attachColumns
    public final Columns attached();                  // the holder of the last attach (null before the first)
    protected abstract void attachColumns(Columns columns, int column);  // generated; a reserved name too
}
public final class Columns {                          // immutable; Table's floats(column), ... read through it
    public float[] floats(int column); /* ints, longs, doubles, booleans, bytes, shorts, chars, references */
}
public final class Cursors {
    public static Table table(Cursor cursor);         // ISE unless positioned
    public static Columns columns(Cursor cursor);     // ISE unless positioned; the table's current holder
    public static int row(Cursor cursor);
}
public final class Queries {
    public static void begin(Query query);            // once before the loop: usable, pool reset
    public static void reset(Query query);            // after each user call: pool reset (one int store)
    public static void end(Query query);              // once after the loop, in a finally: unusable, pool reset
}
public interface EngineContext {                      // Milestone 2 methods, plus:
    Query query(MemberInfo member, String[] all, String[] none, String[] any);  // a Query parameter
}
public final class SystemInfo {                       // Milestone 2's class; its constructor takes these too,
    public List<String> all();                        // from constants of the generated class: the method's
    public List<String> none();                       // aspect, binary names (components and @With in all)
    public List<String> any();
}
```

**Semantics fixed here.** A cursor opened between ticks freezes the structure from `cursor()` (pooled) or its first
`next()` (dedicated) until `next()` returns `false` or `close()`; a dedicated cursor starts over at its next `next()`
after that. The open-cursor count changes once per opening and once per return, however many times `close()` is
called. Recording into `world.commands()` while no cursor is open throws `IllegalStateException`: its owner is the
world, so its recording flag (Milestone 2, scope item 1) is set while the open-cursor count is positive. The buffer
is applied, as one flush in record order, when the open-cursor count drops to zero (its flag cleared first). Pooled
cursors inside systems do not freeze anything (the tick already does). A `Query`, `world.query(...)` and
`world.commands()` obtained from `World` throw during a tick, so does `next()` on a dedicated cursor of a world
query. From Milestone 8, `world.query(...)` and `world.commands()` also throw when called from an observer, between
ticks too (as do `world.store` and `trim`).

**Generated:** system classes gain aspect constants (binary names of `all`, `none`, `any`), one `boolean` per
`@Nullable` component set per table, the null-or-view argument, and for each `Query` parameter
`Queries.begin` once before the loop, `Queries.reset` after each user call and `Queries.end` once after the loop, in
a `finally` (so a throwing system leaves the query unusable). Views implement `attachColumns` instead of `attachView`.
`$C$$Store` gains `get(Cursor)`, re-attaching the chosen view when its `attached()` holder is not
`Cursors.columns(cursor)`.

## Usage examples

All examples use the `@Simulation` group and the components of Milestones 1 and 2, plus these:

```java
@Component public interface Brain { int state(); void state(int state); }
@Component public interface Hitbox { float radius(); void radius(float radius); }
@Component public interface Temperature { float celsius(); void celsius(float celsius); }
@Component public interface Burning {}                // tags
@Component public interface Poisoned {}
@Component public interface Dead {}
```

Filters on systems, a reusable aspect, and an aspect-only system:

```java
@AspectAnnotation(with = Enemy.class, without = {Frozen.class, Dead.class})
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface ActiveEnemy {}

public final class Hazards {
    @Simulation
    @With(Enemy.class)                     // required, not a parameter
    @Without(Frozen.class)
    @WithAny({Burning.class, Poisoned.class})
    void hurt(Health health) { health.points(health.points() - 1); }

    @Simulation
    @ActiveEnemy
    void think(Brain brain, @Read Position position) { ... }

    @Simulation
    @With(Dead.class)                      // no component parameter: the aspect makes it per-entity
    void bury(@EntityId long entity, Commands commands) { commands.destroy(entity); }
}
```

An optional component:

```java
public final class Drift {
    @Simulation
    void drift(Position position, @Nullable @Read Velocity velocity, @Delta float delta) {
        if (velocity != null) {
            position.x(position.x() + velocity.dx() * delta);
        }
    }
}
```

A query parameter, read through stores (vision §7.5, without the ordering constraint of Milestone 4):

```java
public final class Combat {
    @Simulation
    void collide(@Read Position position, @Read Hitbox hitbox,
                 @ActiveEnemy @With({Position.class, Health.class}) Query enemies,
                 @Read Store<Position> positions, Store<Health> healths) {
        for (var cursor = enemies.cursor(); cursor.next(); ) {     // pooled, reset after each call
            var other = positions.get(cursor);                     // no entity lookup
            if (hits(position, hitbox, other)) {
                var health = healths.get(cursor.entity());
                health.points(health.points() - 1);                // written at once
            }
        }
    }
}
```

Between ticks: a query, nested pooled cursors, and structural changes while iterating:

```java
var frozen = world.query(Aspect.with(Frozen.class, Temperature.class));     // once, at setup
var temperatures = world.store(Temperature.class);
var frozenTags = world.store(Frozen.class);

var commands = world.commands();
try (var cursor = frozen.cursor()) {
    while (cursor.next()) {
        if (temperatures.get(cursor).celsius() > 0) {
            frozenTags.remove(commands, cursor.entity());   // world.remove here would throw
        }
    }                                                       // the last next() returned the cursor: removals applied
}                                                           // close() after exhaustion does nothing

var bodies = world.query(Aspect.with(Position.class, Hitbox.class));
for (var a = bodies.cursor(); a.next(); ) {
    for (var b = bodies.cursor(); b.next(); ) { ... }       // pool depth 2 suffices: b returns when exhausted
}
```

Counts, membership, a dedicated cursor and the pool depth:

```java
int burning = world.query(Aspect.with(Burning.class)).count();   // building a query each time: setup code only
boolean frozenNow = frozen.contains(entity);                    // O(1)
var scan = frozen.newCursor();                                  // kept across frames; restarts after exhaustion
try (var injector = Injector.builder()
        .bind(EngineConfig.class, EngineConfig.defaults().cursorPoolDepth(8))   // deeper nesting
        .build()) { ... }
```

Compile errors:

```java
public final class Impossible {
    @Simulation @With(Frozen.class) @Without(Frozen.class)
    void a(Position p) {}                                   // can never match
    @Simulation @Without(Velocity.class)
    void b(Position p, Velocity v) {}                       // a parameter excluded
    @Simulation
    void c(@Nullable Position p) {}                         // only optional components: matches every entity
    @Simulation
    void d(Position p, Query all) {}                        // a Query needs an aspect
    @Simulation @Without(Dead.class)
    void e(@EntityId long entity, Commands commands) {}     // no requirement: matches every entity
    @Simulation @With(Velocity.class)
    void f(Position p, @Nullable Velocity v) {}             // Velocity is required: drop @Nullable
}
```

## Dependencies

- **Milestone 1**: tables, matching hooks on table creation, generated system classes, `SystemInfo`,
  `EngineConfig`, the harness; views (`ComponentView.attachView`, `pointAt`, `$C$$ReadView`), which the `@Nullable`
  argument and `Store.get(cursor)` use.
- **Milestone 2**: `Store<C>` (extended with `get(cursor)`) and its two views chosen per call, `Commands`, its recording
  flag and buffer application (behind `world.commands()`), the frozen-structure guards, `World.trim()`, `EngineContext`
  additions, tags (used in aspects).

## Prerequisites from gaia and inject

**Used, present in the published jars.** Everything Milestones 1 and 2 use, plus gaia-processing 0.1.2
`ProcessingContext.annotationsAnnotatedWith` for reusable aspects (including those declared in class files, whose
meta-annotation has `CLASS` retention) and `AnnotationReader.types(...)` for the `Class<?>[]` elements. jspecify's
`@Nullable` is read as a type annotation of the parameter with javac's own API.

**Missing.** None.

## Test requirements

- **Processor**: generated code for each aspect source (method annotations, parameter annotations, a reusable aspect
  from source and from a class file), `@Nullable` presence locals, `Queries.begin`/`reset`/`end` (begin and end once
  per run, end in a `finally`), the store's `Columns` cache; an aspect-only per-entity system compiles; no warning
  under `-Xlint:all,-processing -Werror`. Milestone 1's "no component parameter" and "`@Nullable` component" tests
  are replaced by this milestone's rules (the first as the relaxed check below, the second by the `@Nullable` checks
  and positive tests). A compile-error test, with message and line, for each check: a non-component in an aspect
  annotation; an empty array in `@With`, `@Without` or `@WithAny`; an `@AspectAnnotation` whose three elements are
  empty; a class both required and excluded (by annotations, a parameter, or a reusable aspect); every `withAny`
  alternative excluded; a parameter or `@Nullable` parameter excluded by `@Without`; only `@Nullable` components and
  no other requirement; `@Nullable C` with `C` required by the aspect; `@Nullable` on a non-component parameter;
  `@Nullable` on a tag (Milestone 2's tag-parameter error); `@Read` or `@Nullable` on a `Query`; a `Query` without a
  requirement (no aspect, or exclusions only); an impossible aspect on a `Query`; a system without component
  parameters whose aspect has no requirement (the relaxed check, its Milestone 1 and 2 tests updated); aspect
  annotations on a parameter of another type; aspect annotations on a method that is not a system.
- **Runtime unit tests** (`ecs`): bit-set matching (all, none, any) for tables created before and after build;
  engine build failing on an aspect naming an absent component; `Aspect` validation (empty `without`/`withAny`, no
  requirement, impossible); `Aspect` equality: equal (and equal hash codes) across argument order and duplicates,
  unequal when `with`, `without` or `withAny` differ, including the same class moved from one set to another;
  `world.query` returning a new query per call, and IAE for a non-component; `count` and `contains`, `contains` after
  table creation; pool depth and its failure; `cursorPoolDepth` IAE below 1 and above 32; pool reset; cursor return
  on exhaustion and on `close`, `close` after exhaustion counting once, out-of-order returns, the open count exact
  throughout (a `world.commands()` buffer not applied while another cursor is still open); a returned cursor's
  `next`, `entity` and `close`; dedicated cursor restart; the freeze and its end, each guarded call throwing and each
  legal call working while frozen; `world.commands()` applied at the last close, rejected with no cursor open (also
  through a retained reference); `tick` rejected with an open cursor; queries, `world.query`, `world.commands()` and
  dedicated-cursor `next()` rejected during a tick; a `Query` parameter retained by its host rejected outside the
  run, also after its system threw, and its `newCursor()` rejected inside it; `Store.get(cursor)` on a
  positioned and an unpositioned cursor, on a table lacking `C`, and across a table change; the view it returns is the
  one `get(entity)` returns (re-pointed, a read view on a `@Read` store); `get(cursor)` on a tag store. Exact values
  after interleaved attaches: `get(cursor)` in table A, `get(entity)` in table B, `get(cursor)` in A again; the same
  with a recorded add and with a world-owned store's immediate add in between; a writable parameter store read by
  cursor during its run, then between ticks through a `world.query` cursor in the same table (the read view returned,
  correct values, its setter throws); two cursors over different tables, and over the same table, read alternately
  through one store, with `get(a) == get(b)` (one instance). While a cursor is open between ticks, writes through a
  `get(entity)` view and a `get(cursor)` view of a world-owned store work. The store cache after
  array replacement, each reading exact values: read through a cursor, grow the same table past its capacity (through
  `world.commands()` applied at close), read again in a new scan; the same after `World.trim()`; a store read through
  a `Query` parameter's cursor by a system before a `@Flush` whose buffer grows the same table past its capacity,
  then read through the same store (retained by its host) by a later system of the same tick, and by the first
  system on the next tick.
- **End-to-end** (`ecs-tests`): `hurt`, `think`, `bury`, `drift` and `collide` with exact results over tables that match
  and tables that do not; a writable `@Nullable` component written on tables that have it, `null` elsewhere; a `break`
  out of a pooled loop leaks nothing over 10,000 ticks; nested pooled loops; the between-ticks example.
- **`ZeroAllocationTest`** extended: the five systems above in the group; between ticks, a `world.query` scan (the
  query built at setup) with nested pooled cursors, `Store.get(cursor)`, and `Frozen` toggled on a rotating 1 % of the
  scanned entities through `world.commands()` while a cursor is open. Exactly 0 bytes after warm-up.

## Acceptance criteria

### Functional

- `./mvnw verify` passes, with every processor check covered by its compile-error test.
- No structural change happens while a cursor opened between ticks is open, as tested above.

### Performance

Harness rules of Milestone 1. Ratios are `library` / `accessorBaseline`; `library` / `idiomaticBaseline` reported.

- **`AspectFilterBenchmark`**: `hurt` (with, without, withAny) over 10k / 100k / 1M entities in 8 tables, half of them
  matching; the baselines loop over the same matching tables. Threshold ≥ 0.90 / 0.95 / 0.95.
- **`OptionalComponentBenchmark`**: `drift` over 100k / 1M entities in two equal tables, one with `Velocity`; the
  accessor baseline has the same per-table presence local. Threshold ≥ 0.95.
- **`QueryBenchmark`**: a `Query` parameter of a per-entity system over 1k entities, each call scanning the query's 1k
  entities (over 4 tables) with `Store.get(cursor)`, 1M reads per tick; each read takes `x()` and `y()` and applies a
  data-dependent distance test (as `hits` does), which vectorizes in neither loop. Accessor baseline: a hand-written
  nested loop whose inner loop attaches a hand-written view to each table once and runs a counted loop over its rows,
  re-pointing it. Threshold ≥ 0.70, provisional until the plan's first measurement (set from the flyweight model; the
  milestone's code review confirms or revises it with the numbers): the library's inner loop advances a cursor (row
  increment, table switch), checks the positioned cursor, the store's world access and owner flags, and compares the
  view's holder per read, which the JIT cannot turn into a counted, unrolled loop as it does the baseline's. Method
  `pairs` (vision §7.5's pairwise loop): a per-entity system matching one entity runs two nested pooled cursors over the
  same `Query` parameter (1k entities over 4 tables) and reads `Position` through one store at both cursors per inner
  row (`get(a)`, `x` and `y` into locals, then `get(b)`, compare), 2M reads per tick, so three quarters of the reads
  follow a read in another table; baseline: two hand-written views, one per cursor, each attached once per table and
  re-pointed per row. `pairs` / its baseline is reported, without a threshold: it measures the view's re-attachments,
  and a ratio below 0.50 is raised at the milestone's code review with one view per pool slot as the proposed fix (it
  would change "one view per store", vision §7.5).
- **`QueryLookupBenchmark`**: 100k entities over 64 tables, a query matching 32 of them; `@Param`s select the
  operation and the setting. `count()`: baseline a hand-written sum of the sizes of the matching tables;
  `contains(entity)` on random live handles: baseline the same handle decode, record lookup and per-table-id flag,
  hand-written. Settings: `parameter`, a `Query` parameter of a per-entity system over the 100k entities calling the
  operation once per entity (the run-flag check); `world`, a `world.query` query between ticks called 100k times per
  operation (the in-tick check). No component is read, so the accessor and idiomatic baselines are the same code.
  Threshold ≥ 0.90 for each of the four combinations.
- **`CursorScanBenchmark`**: between ticks, one scan of 100k entities with `Temperature` with
  `Store.get(cursor)`, toggling `Frozen` on 1 % of them (added if absent, removed if present, a rotating selection)
  through `world.commands()`, applied at close, so the world's size stays constant. Accessor baseline: the same scan
  through a hand-written `Temperature` view attached per table and re-pointed per row, the same table moves
  (swap-remove and append) applied after the scan as in `CommandsBenchmark`; idiomatic baseline: the same, indexing the
  `float[]` directly. Threshold ≥ 0.70. Its allocation check warms up over at least one full rotation of the 1 %
  selection, so both tables have reached their capacities.
- **Non-regression**: Milestone 2's `WorldChurnBenchmark`, `CommandsBenchmark` and `StoreAccessBenchmark`, and Milestone
  1's `IterationBenchmark`, with this milestone's open-cursor checks and the `Columns` holder, against the build
  before it: Milestone 1's non-regression rule (after / before ≥ 0.95).

All library methods join `BenchmarkAllocationTest` (exactly 0 bytes per operation); `gc.alloc.rate.norm` is reported.
Building queries (`world.query`, query parameters at engine build)
is setup: no throughput criterion.
