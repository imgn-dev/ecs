# Milestone 3: Aspects and queries

Systems filter the entities they run on with aspects, take optional components, and iterate other sets of entities
through queries; code between ticks queries the world with cursors that freeze its structure while open.

## Scope

1. **Aspect annotations** (§7.4): `@With`, `@Without`, `@WithAny` and reusable aspect annotations (meta-annotated, see
   the open point below), on system methods and on `Query` parameters. Component parameters (except `@Nullable` ones)
   join `all`; several sources of one kind are united; tags are allowed everywhere. A system whose only requirement
   comes from aspect annotations is a per-entity system (§3.2 system kinds).
2. **Matching** (§6 matching, §7.4): each aspect becomes three bit sets of component ids at engine build (all, none,
   any); a table is tested once, when it is created or when the system or query is built.
3. **Impossible aspects** (§4.1): compile errors when an aspect can never match; `world.query` rejects them at run
   time.
4. **Optional components** (§3.2 parameter table, §4.1): `@Nullable C` (jspecify) receives `null` on tables without
   `C`; presence is a per-table local, write-back only where present; a system whose components are all `@Nullable`
   and that has no other requirement is a compile error.
5. **`Query` parameters** (§7.5): read-only, built at engine build from the parameter's aspect annotations; `count()`,
   `contains(entity)`, `cursor()`.
6. **`world.query(Aspect)`** (§7.5) between ticks, built once and reused; using it during a tick throws.
7. **Cursors** (§7.5): a small preallocated pool per query, depth set in `EngineConfig`, failing fast beyond it; a
   pooled cursor returns when `next()` returns `false` or on `close()`; generated loops reset each `Query`
   parameter's pool after every user call (one `int` store); `newCursor()` for dedicated cursors kept by code between
   ticks.
8. **Frozen structure between ticks** (§7.3, §7.5): while a cursor opened between ticks is open, structural calls on
   `World` and world stores throw; `world.commands()` records changes, applied when the last open cursor closes;
   `tick` throws while such a cursor is open (§4.3).
9. **`Store.read(cursor, into)`** (§7.5, [typed-stores](../decisions/typed-stores.md)): reads the cursor's current
   row without an entity lookup.

## Non-goals

- `@Changed`, `@Added` and change tracking enabled by queries: Milestone 7. Aspects on observers: Milestone 8.
- Retention checks on aspect annotations (§7.9): Milestone 4, with the other retention checks.
- Aspect and query components counting as reads for scheduling, per-worker pools and `Query` instances: Milestone 11.
- No-entity systems taking a `Query`: Milestone 4 (until then a system still needs a component parameter or, from
  this milestone, an aspect requirement).

## Modules

- **`ecs-processor`**: reads aspect annotations on methods and `Query` parameters (meta-annotation through
  `ProcessingContext.annotationsAnnotatedWith`), computes aspects, generates the `@Nullable` presence locals and the
  pool resets, records each aspect as binary names; the checks below.
- **`ecs`**: the annotations, `Aspect`, `Query`, `Cursor`, matching with bit sets, cursor pools, the open-cursor count
  and `world.commands()`, `Store.read(cursor, into)`, `EngineConfig.cursorPoolDepth`.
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
    public static Aspect with(Class<?>... components);
    public Aspect without(Class<?>... components);
    public Aspect withAny(Class<?>... components);
}

public final class Query {
    public int count();
    public boolean contains(long entity);             // false for a dead or stale handle; IAE if provisional
    public Cursor cursor();                           // pooled; ISE when the pool is exhausted
    public Cursor newCursor();                        // dedicated; allocates, for setup
}

public final class Cursor implements AutoCloseable {
    public boolean next();
    public long entity();                             // ISE unless positioned on a row
    @Override public void close();
}

public abstract class Store<C> {                      // Milestone 2 methods, plus:
    public abstract void read(Cursor cursor, C into); // ISE unless positioned; IAE if the row's table lacks C
}

public interface World {                              // Milestone 2 methods, plus:
    Query query(Aspect aspect);                       // IAE: a non-component or an impossible aspect
    Commands commands();                              // applied when the last open cursor closes
}

public final class EngineConfig {                     // plus:
    public EngineConfig cursorPoolDepth(int depth);   // default 4; IAE if < 1
}
```

The meta-annotation is `@AspectAnnotation`, in line with `@GroupingAnnotation`, `@PhaseAnnotation` and
`@ValueAnnotation`, so that `Aspect` stays the value type of `world.query(Aspect.with(...))`
([aspect-annotation-name](../decisions/aspect-annotation-name.md)).

**Semantics fixed here.** A cursor opened between ticks freezes the structure from `cursor()` (pooled) or its first
`next()` (dedicated) until `next()` returns `false` or `close()`; a dedicated cursor starts over at its next `next()`
after that. Recording into `world.commands()` while no cursor is open throws `IllegalStateException`; the buffer is
applied, as one flush in record order, when the open-cursor count drops to zero. Pooled cursors inside systems do not
freeze anything (the tick already does). A `Query`, `world.query(...)` and `world.commands()` obtained from `World`
throw during a tick; `Query` parameters work only inside their system's run.

**Generated:** system classes gain aspect constants (binary names of `all`, `none`, `any`), one `boolean` per
`@Nullable` component set per table, the null-or-flyweight argument, and a pool reset per `Query` parameter after each
user call. `$C$$Store` gains `read(Cursor, C)`.

## Usage examples

All examples use the `@Simulation` group and the components of Milestones 1 and 2.

Filters on systems, and a reusable aspect:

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
}
```

An optional component:

```java
public final class Drift {
    @Simulation
    void drift(Position position, @Nullable @Read Velocity velocity, @Delta float delta) {
        if (velocity != null) {
            position.x += velocity.dx * delta;
        }
    }
}
```

A query parameter, read through stores (vision §7.5, without the ordering constraint of Milestone 4):

```java
public final class Combat {
    private final Position other = new Position();
    private final Health health = new Health();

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
var temperature = new Temperature();

var commands = world.commands();
try (var cursor = frozen.cursor()) {
    while (cursor.next()) {
        temperatures.read(cursor, temperature);
        if (temperature.celsius > 0) {
            frozenTags.remove(commands, cursor.entity());   // world.remove here would throw
        }
    }
}                                                           // last cursor closed: the removals apply

var bodies = world.query(Aspect.with(Position.class, Hitbox.class));
for (var a = bodies.cursor(); a.next(); ) {
    for (var b = bodies.cursor(); b.next(); ) { ... }       // pool depth 2 suffices: b returns when exhausted
}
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
}
```

## Dependencies

- **Milestone 1**: tables, matching hooks on table creation, generated system classes, `EngineConfig`, the harness.
- **Milestone 2**: `Store<C>` (extended with `read(cursor, into)`), `Commands` and buffer application (behind
  `world.commands()`), the frozen-structure guards, tags (used in aspects).

## Prerequisites from gaia and inject

**Used, present in the published jars.** Everything Milestones 1 and 2 use, plus gaia-processing 0.1.2
`ProcessingContext.annotationsAnnotatedWith` for reusable aspects (including those declared in class files, whose
meta-annotation has `CLASS` retention) and `AnnotationReader.types(...)` for the `Class<?>[]` elements. jspecify's
`@Nullable` is read as a type annotation of the parameter with javac's own API.

**Missing.** None.

## Test requirements

- **Processor**: generated code for each aspect source (method annotations, parameter annotations, a reusable aspect
  from source and from a class file), `@Nullable` presence locals, pool resets; no warning under
  `-Xlint:all,-processing -Werror`. A compile-error test, with message and line, for each check: a non-component in
  an aspect annotation; a class both required and excluded (by annotations, a parameter, or a reusable aspect);
  every `withAny` alternative excluded; a parameter or `@Nullable` parameter excluded by `@Without`; only `@Nullable`
  components and no other requirement; `@Nullable` on a non-component parameter; `@Read` or `@Nullable` on a `Query`;
  a `Query` without an aspect; an impossible aspect on a `Query`; aspect annotations on a parameter of another type;
  an aspect annotation type without `METHOD` or `PARAMETER` target used there.
- **Runtime unit tests** (`ecs`): bit-set matching (all, none, any) for tables created before and after build;
  `Aspect` validation; `count` and `contains`; pool depth and its failure; pool reset; cursor return on exhaustion and
  `close`; dedicated cursor restart; the freeze and its end; `world.commands()` applied at the last close, rejected
  with no cursor open; `tick` rejected with an open cursor; queries, `world.query` and `world.commands()` rejected
  during a tick; `Store.read(cursor, into)` on a positioned and an unpositioned cursor, and on a table lacking `C`.
- **End-to-end** (`ecs-tests`): `hurt`, `think`, `drift` and `collide` with exact results over tables that match and
  tables that do not; a `break` out of a pooled loop leaks nothing over 10,000 ticks; nested pooled loops; the
  between-ticks example.
- **`ZeroAllocationTest`** extended: the four systems above in the group; between ticks, a `world.query` scan with
  nested pooled cursors, `Store.read(cursor, into)`, and 1 % of entities changed through `world.commands()` while a
  cursor is open. Exactly 0 bytes after warm-up.

## Acceptance criteria

### Functional

- `./mvnw verify` passes, with every processor check covered by its compile-error test.
- The open point above is settled at the plan's gate, and the vision updated to match, before implementation.
- No structural change happens while a cursor opened between ticks is open, as tested above.

### Performance

Harness rules of Milestone 1. Ratios are `library` / `flyweightBaseline`; `library` / `idiomaticBaseline` reported.

- **`AspectFilterBenchmark`**: `hurt` (with, without, withAny) over 10k / 100k / 1M entities in 8 tables, half of them
  matching; the baselines loop over the same matching tables. Threshold ≥ 0.90 / 0.95 / 0.95.
- **`OptionalComponentBenchmark`**: `drift` over 100k / 1M entities in two equal tables, one with `Velocity`; the
  flyweight baseline has the same per-table presence local. Threshold ≥ 0.95.
- **`QueryBenchmark`**: 1k entities each scanning a query of 1k with `Store.read(cursor, into)`, 1M reads per tick;
  baseline: the same flyweight loads over the same tables in a hand-written nested loop. Threshold ≥ 0.70.
- **`QueryLookupBenchmark`**: `count()` and `contains(entity)` on random live handles, 100k entities over 64 tables.
  Throughput reported.
- **`CursorScanBenchmark`**: between ticks, one scan of 100k entities with `Store.read(cursor, into)`, 1 % removed
  through `world.commands()` and applied at close. Threshold ≥ 0.70 of a hand-written scan over the same arrays.

All benchmarks: `gc.alloc.rate.norm` < 0.01 B/op. Building queries (`world.query`, query parameters at engine build)
is setup: no throughput criterion.
