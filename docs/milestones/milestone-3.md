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
4. **Optional components** (§3.2 parameter table, §4.1): `@Nullable C` (jspecify) receives `null` on tables without
   `C`; presence is a per-table local, and the `$C$$Impl` is attached (its fields loaded and written back) only where
   present; a system whose components are all `@Nullable` and that has no other requirement is a compile error, and so
   is `@Nullable C` with `C` in the aspect's `all` (a `C` in `any` is allowed). `@Nullable` on a tag stays Milestone
   2's tag-parameter error (use `Store<Tag>`). Milestone 1's "`@Nullable` component" error is replaced by these rules.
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
   `destroy`, both `add`s, `remove` and `trim` throw ISE, as do the immediate `add`/`remove` of every store; reads,
   `has`, `isAlive`, `entityCount`, `Store.write` (through a `world.store` store: a parameter store writes only during
   its owner's run, Milestone 2), recording into `world.commands()`, `world.store`, `world.query` and
   `world.commands()` stay legal. `world.commands()` records changes, applied when the last open cursor closes; `tick`
   throws while such a cursor is open (§4.3), after the delta and running-tick checks (Milestone 5 fixes the order).
9. **`Store.read(cursor, into)`** (§7.5, [typed-stores](../decisions/typed-stores.md)): reads the cursor's current
   row without an entity lookup. A table's column arrays live in an immutable holder (`Columns`), and every change of
   its arrays (growth, `World.trim()`, from Milestone 7 stamp columns added to an existing table) builds a new holder;
   Milestone 1's `Table` accessors read through it, so generated loops are unchanged. The store caches the last
   holder it read with its component's arrays from it, and refreshes them only when the cursor's holder differs: one
   reference compare per read, whose key changes whenever the arrays do, across scans, flushes and `trim`. While
   consecutive reads stay in one table, no read does a column lookup; reads alternating between cursors in different
   tables (the pairwise loop of §7.5) refresh on each switch, which `QueryBenchmark` measures.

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
  and `world.commands()`, `Store.read(cursor, into)`, `EngineConfig.cursorPoolDepth`; `be.imgn.ecs.spi` gains the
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
    public Set<Class<?>> required();                  // the three sets, unmodifiable, for World.query and
    public Set<Class<?>> excluded();                  // ecs-testing (with(), without() and withAny() name the
    public Set<Class<?>> alternatives();              // builders)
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
    public abstract void read(Cursor cursor, C into); // ISE unless positioned; IAE if the row's table lacks C
}

public interface World {                              // Milestone 2 methods, plus:
    Query query(Aspect aspect);                       // a new query; IAE: non-component, impossible, no requirement
    Commands commands();                              // applied when the last open cursor closes
}

public final class EngineConfig {                     // plus:
    public EngineConfig cursorPoolDepth(int depth);   // a copy; default 4; IAE unless 1 ≤ depth ≤ 32
    public int cursorPoolDepth();                     // the configured depth
}

// be.imgn.ecs.spi (generated code only)
public final class Table {                            // Milestone 1's class, plus:
    public Columns columns();                         // the current holder; a new one whenever the arrays change
    public boolean matches(long[] all, long[] none, long[] any);  // engine-only; replaces containsAll; any null:
}                                                     // no alternative required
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
public final class SystemInfo {                       // Milestone 2's class, plus the method's aspect, binary names
    public SystemInfo withAspect(String[] all, String[] none, String[] any);  // a copy with that aspect, written
    public List<String> all();                        // inline by the contribution; without it, all is the
    public List<String> none();                       // components and none and any are empty; components
    public List<String> any();                        // include @Nullable ones, all leaves them out
}
public abstract class StoreSupport {                  // Milestone 2's class, plus:
    public abstract boolean frozen();                 // a tick runs or a cursor opened between ticks is open
}
```

**Semantics fixed here.** A cursor opened between ticks freezes the structure from `cursor()` (pooled) or its first
`next()` (dedicated) until `next()` returns `false` or `close()`; a dedicated cursor starts over at its next `next()`
after that. The open-cursor count changes once per opening and once per return, however many times `close()` is
called. Recording into `world.commands()` while no cursor is open throws `IllegalStateException`: its owner is the
world, so its recording flag (Milestone 2, scope item 1) is set while the open-cursor count is positive. The buffer
is applied, as one flush in record order, when the open-cursor count drops to zero (its flag cleared first). Pooled
cursors inside systems do not freeze anything (the tick already does); a `Query` parameter's cursor is valid only
within the call that obtained it ([query-cursors](../decisions/query-cursors.md)). A `Query`, `world.query(...)` and
`world.commands()` obtained from `World` throw during a tick, so does `next()` on a dedicated cursor of a world
query. From Milestone 8, `world.query(...)` and `world.commands()` also throw when called from an observer, between
ticks too (as do `world.store` and `trim`).

**Generated:** contributions pass each system's aspect (binary names of `all`, `none`, `any`) through
`SystemInfo.withAspect`, inline, when it differs from the component parameters; system classes gain one `boolean` per
`@Nullable` component set per table, the argument (`null` or the parameter's `$C$$Impl`), and for each `Query`
parameter `Queries.begin` once before the loop, `Queries.reset` after each user call and `Queries.end` once after the
loop, in a `finally` (so a throwing system leaves the query unusable). `$C$$Store` gains `read(Cursor, C)` with its
cache (a `Columns` field and a `$C$$Impl` view attached to the component's arrays from it), refreshed when
`Cursors.columns(cursor)` is another holder; it copies the row into `into` through the component's own members
(`$C$$Impl.$copyTo`), as `read(long, C)` does.

## Usage examples

All examples use the `@Simulation` group and the components of Milestones 1 and 2, plus these:

```java
@Component public class Brain { public int state; }  // fields
@Component public interface Hitbox { float radius(); void radius(float radius); }        // accessors
@Component public interface Temperature { float celsius(); void celsius(float celsius); }
@Component public interface Burning {}               // tags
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
    void hurt(Health health) { health.points--; }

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
    private final Position other;                         // scratch values of the host
    private final Health health = new Health();

    @Inject
    public Combat(World world) {
        other = world.newValue(Position.class);           // Position is an interface
    }

    @Simulation
    void collide(@Read Position position, @Read Hitbox hitbox,
                 @ActiveEnemy @With({Position.class, Health.class}) Query enemies,
                 @Read Store<Position> positions, Store<Health> healths) {
        for (var cursor = enemies.cursor(); cursor.next(); ) {     // pooled, reset after each call
            positions.read(cursor, other);
            if (hits(position, hitbox, other)) {
                healths.read(cursor.entity(), health);
                health.points--;
                healths.write(cursor.entity(), health);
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
var temperature = world.newValue(Temperature.class);                        // an interface

var commands = world.commands();
try (var cursor = frozen.cursor()) {
    while (cursor.next()) {
        temperatures.read(cursor, temperature);
        if (temperature.celsius() > 0) {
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
  `EngineConfig`, the harness.
- **Milestone 2**: `Store<C>` (extended with `read(cursor, into)`), `Commands`, its recording flag and buffer
  application (behind `world.commands()`), the frozen-structure guards, `World.trim()`, `EngineContext` additions,
  tags (used in aspects).

## Prerequisites from gaia and inject

**Used, present in the published jars.** Everything Milestones 1 and 2 use, plus gaia-processing 0.2.0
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
  run, also after its system threw, and its `newCursor()` rejected inside it; `Store.read(cursor, into)` on a
  positioned and an unpositioned cursor, on a table lacking `C`, and across a table change. The store cache after
  array replacement, each reading exact values: read through a cursor, grow the same table past its capacity (through
  `world.commands()` applied at close), read again in a new scan; the same after `World.trim()`; a store read through
  a `Query` parameter's cursor by a system before a `@Flush` whose buffer grows the same table past its capacity,
  then read through the same store (retained by its host) by a later system of the same tick, and by the first
  system on the next tick.
- **End-to-end** (`ecs-tests`): `hurt`, `think`, `bury`, `drift` and `collide` with exact results over tables that
  match and tables that do not; a writable `@Nullable` component, of each shape, written on tables that have it and
  untouched elsewhere; a `break` out of a pooled loop leaks nothing over 10,000 ticks; nested pooled loops; the
  between-ticks example.
- **`ZeroAllocationTest`** extended: the five systems above in the group; between ticks, a `world.query` scan (the
  query built at setup) with nested pooled cursors, `Store.read(cursor, into)`, and `Frozen` toggled on 1 % of the
  scanned entities through `world.commands()` while a cursor is open. Exactly 0 bytes after warm-up.

## Acceptance criteria

### Functional

- `./mvnw verify` passes, with every processor check covered by its compile-error test.
- No structural change happens while a cursor opened between ticks is open, as tested above.

### Performance

Harness rules and method names of Milestone 1 (vision §8.5): a single-shape benchmark has `accessor` /
`accessorBaseline` and `field` / `fieldBaseline`, its threshold applies to each shape, and `accessor` / `field` is
reported; a mixed-shape one has `library` / `shapeBaseline`; both report the ratios to `idiomaticBaseline`. Tags have
no shape.

- **`AspectFilterBenchmark`** (single-shape, both shapes: `hurt`'s health component as a field class or with accessor
  pairs): `hurt` (with, without, withAny) over 10k / 100k / 1M entities in 8 tables, half of them matching; the
  baselines loop over the same matching tables. Threshold ≥ 0.90 / 0.95 / 0.95.
- **`OptionalComponentBenchmark`** (single-shape, both shapes: `Position` and `Velocity` of one shape): `drift` over
  100k / 1M entities in two equal tables, one with `Velocity`; `accessorBaseline` and `fieldBaseline` have the same
  per-table presence local. Threshold ≥ 0.95.
- **`QueryBenchmark`** (single-shape, both shapes: the system's component and the `Position` read through the store
  of one shape); `@Param` `pattern`. `scan`: a `Query` parameter of a per-entity system over 1k entities, each call
  scanning the query's 1k entities (over 4 tables) with `Store.read(cursor, into)`, 1M reads per tick.
  `accessorBaseline` and `fieldBaseline`: a hand-written nested loop whose inner loop fetches each table's columns once
  and runs a counted loop over its rows with the same copies into the scratch value through its members. Threshold
  ≥ 0.10, set from the measured ratios (0.15 and 0.21) after this milestone's perf pass
  ([benchmark-criteria](../decisions/benchmark-criteria.md)): the library's inner loop advances a cursor (row
  increment, table switch) and compares the cached holder per read, which the JIT cannot turn into a counted, unrolled
  loop as it does the baseline's. `pairs` (vision §7.5's
  pairwise loop): a per-entity system matching one entity runs two nested pooled cursors over the same `Query`
  parameter (1k entities over 4 tables) and reads `Position` through one store at both cursors per inner row, 2M reads
  per tick, so three quarters of the reads follow a read in another table; baselines as for `scan`, the columns of
  both tables held in locals. Its ratios are reported, without a threshold: they measure the single-entry cache's
  refreshes, and a ratio below 0.50 is raised at the milestone's code review with a per-cursor cache as the proposed
  fix.
- **`QueryLookupBenchmark`** (single-shape, accessor only: the operations read no component, so the shape cannot
  change them): 100k entities over 64 tables, a query matching 32 of them; `@Param`s select the operation and the
  setting. `count()`: `accessorBaseline` a hand-written sum of the sizes of the matching tables; `contains(entity)` on
  random live handles: `accessorBaseline` the same handle decode, record lookup and per-table-id flag, hand-written;
  `idiomaticBaseline` the same operation, from a loop indexing the arrays directly in the `parameter` setting.
  Settings: `parameter`, a `Query` parameter of a per-entity system over the 100k entities calling the operation once
  per entity (the run-flag check); `world`, a `world.query` query between ticks called 100k times per operation (the
  in-tick check). Threshold `accessor` / `accessorBaseline` ≥ 0.90 for each of the four combinations.
- **`CursorScanBenchmark`** (single-shape, both shapes: `Temperature` of each shape; `Frozen` is a tag): between
  ticks, one scan of 100k entities with `Temperature` with `Store.read(cursor, into)`, toggling `Frozen` on 1 % of
  them (added if absent, removed if present, a rotating selection) through `world.commands()`, applied at close, so the
  world's size stays constant. `accessorBaseline` and `fieldBaseline`: the same scan over the same arrays, the same
  table moves (swap-remove and append) applied after the scan as in `CommandsBenchmark`; `idiomaticBaseline`: the
  same with direct row indexes. Threshold ≥ 0.20, set from the measured ratios (0.26 and 0.30) after this
  milestone's perf pass ([benchmark-criteria](../decisions/benchmark-criteria.md)).
- **Non-regression**: Milestone 2's `WorldChurnBenchmark` and `CommandsBenchmark`, with this milestone's
  open-cursor checks, against the build before it: Milestone 1's non-regression rule (after / before ≥ 0.95).

Every benchmark workload allocates exactly 0 bytes over N ticks after warm-up, counted per thread (the loop thread
and every worker) as Milestone 1's harness does ([benchmark-criteria](../decisions/benchmark-criteria.md)); JMH's
`-prof gc` is not a criterion. Building queries (`world.query`, query parameters at engine build) is setup: no
throughput criterion.
