# Plan: Milestone 3

Implements [Milestone 3](../milestones/milestone-3.md) (aspects and queries) on the Milestone 2 code. The milestone
document is the specification; this plan settles how, and the details the milestone leaves open. The owner approved
Milestone 2 on 2026-12-06 and asked for Milestone 3 without a plan gate.

## Order of work

Four branches off `ecs-design`, each a worktree under `.claude/worktrees/`, squashed and merged back in this order:

1. `m3-runtime` (step 1) and `m3-processor` (step 2), in parallel: they touch different modules, and the processor
   names runtime types by name only, so it builds against the contract below before the runtime exists.
2. `m3-e2e` (step 3), after both: end-to-end tests and `ZeroAllocationTest`.
3. `m3-bench` (step 4), after both, in parallel with step 3: the benchmarks and their allocation tests.
4. Step 5 (records) on `ecs-design`.

`./mvnw clean verify` passes on each branch before it merges, and on `ecs-design` after each merge.

## Contract between generated code and the runtime

Steps 1 and 2 run in parallel, so they share these signatures exactly. Everything else is the owning step's choice.

```java
// be.imgn.ecs
@Retention(CLASS) @Target({METHOD, PARAMETER}) public @interface With { Class<?>[] value(); }
@Retention(CLASS) @Target({METHOD, PARAMETER}) public @interface Without { Class<?>[] value(); }
@Retention(CLASS) @Target({METHOD, PARAMETER}) public @interface WithAny { Class<?>[] value(); }
@Retention(CLASS) @Target(ANNOTATION_TYPE) public @interface AspectAnnotation {
    Class<?>[] with() default {}; Class<?>[] without() default {}; Class<?>[] withAny() default {};
}
public final class Query { /* count, contains, cursor, newCursor */ }
public final class Cursor implements AutoCloseable { /* next, entity, close */ }
public abstract class Store<C> {
    public abstract void read(Cursor cursor, C into);   // added
}

// be.imgn.ecs.spi
public final class Columns {                  // immutable holder of a table's column arrays
    public boolean[] booleans(int column); /* bytes, shorts, chars, ints, longs, floats, doubles, references */
}
public final class Table {
    public Columns columns();                 // added; a new holder whenever the arrays change
}
public final class Cursors {
    public static Table table(Cursor cursor);     // ISE unless positioned on a row
    public static Columns columns(Cursor cursor); // ISE unless positioned on a row
    public static int row(Cursor cursor);         // unchecked: call after columns(cursor)
}
public final class Queries {
    public static void begin(Query query);    // usable, pool reset
    public static void reset(Query query);    // pool reset
    public static void end(Query query);      // unusable, pool reset
}
public interface EngineContext {
    Query query(MemberInfo member, String[] all, String[] none, String[] any);  // added; build only (ISE after),
                                              // ISE naming member and component if a descriptor is absent
}
public final class SystemInfo {
    // added: all four arrays copied; components are every component parameter's type, @Nullable ones included
    public SystemInfo(String host, String method, int declarationIndex, String group, boolean flush,
                      String[] components, String[] all, String[] none, String[] any);
    public List<String> all(); public List<String> none(); public List<String> any();
    // Milestone 1 and 2 constructors stay: all = components, none and any empty
}
```

Generated `$C$$Store.read(Cursor, C)` (a tag's skips the view and the copy):

```java
private @Nullable Columns cursorColumns;           // the holder the view is attached to
private final $C$$Impl cursorView = new $C$$Impl();

@Override
public void read(Cursor cursor, C into) {
    requireNonNull(into, "into");
    checkAccess();
    var columns = Cursors.columns(cursor);
    if (columns != cursorColumns) {
        attachCursor(cursor, columns);
    }
    cursorView.$row(Cursors.row(cursor));
    cursorView.$copyTo(into);
}

private void attachCursor(Cursor cursor, Columns columns) {
    int column = Cursors.table(cursor).column(componentId());
    if (column < 0) {
        throw support().missing(cursor.entity(), componentId());
    }
    cursorView.$attach(columns, column);
    cursorColumns = columns;
}
```

`$C$$Impl` gains `$attach(Columns columns, int first)` (the body of `$attach(Table, int)` over the holder; the
`Table` overload stays, so generated loops are unchanged) and `$copyTo(C into)`: the attached row's cells copied into
`into` through the component's own members, as `$copyOut` does from a table.

Generated system loop (a `Query` parameter `q0`, a `@Nullable` component parameter `c1`; without a `Query`
parameter there is no `try`):

```java
public void run(float delta) {
    Queries.begin(q0);
    try {
        for (int t = 0, count = tableCount; t < count; t++) {
            var table = tables[t];
            int n = table.size();
            if (n == 0) continue;
            c0.$attach(table, table.column(id0));
            int f1 = table.column(id1);
            boolean p1 = f1 >= 0;
            if (p1) c1.$attach(table, f1);
            for (int row = 0; row < n; row++) {
                c0.$row(row);
                if (p1) c1.$row(row);
                c0.$load();
                if (p1) c1.$load();
                host.m(c0, p1 ? c1 : null, q0);
                Queries.reset(q0);
                c0.$store();
                if (p1) c1.$store();
            }
        }
    } finally {
        Queries.end(q0);
    }
}
```

The contribution builds each system's `SystemInfo` with the four arrays, and one query per `Query` parameter through
`context.query(infoN, all, none, any)`, passed to the system's constructor in parameter order.

## Step 1: runtime (`ecs`)

### Public API (`be.imgn.ecs`)

- **`With`, `Without`, `WithAny`, `AspectAnnotation`**: as in the contract, documented as the milestone states.
- **`Aspect`**, final, immutable: `with(Class<?>...)` (static), `without(Class<?>...)` and `withAny(Class<?>...)`
  return new aspects whose sets are the union with the arguments; `without` and `withAny` throw IAE when empty; null
  arguments or elements throw NPE. Three `Set<Class<?>>` (unmodifiable), value `equals`/`hashCode` over them, a
  `toString` listing them. Validation against the world (non-component, no requirement, impossible) is
  `world.query`'s.
- **`Query`**, final: holds its internal state (below) in one private field; `count`, `contains`, `cursor`,
  `newCursor`. The usability check is one field read on the fast path: a parameter query's `usable` flag is set by
  `Queries.begin` and cleared by `end`; a world query's is always clear, and its slow path throws only while the world
  ticks.
- **`Cursor`**, final, `AutoCloseable`. The iteration state lives in `Cursor` itself, so `next()`'s fast path is one
  increment and one compare against the current table's size, cached when the cursor enters the table; entering the
  next non-empty matched table, opening, and returning are the slow path. `entity()` and the `Cursors` accessors check
  positioning with one unsigned compare of the row against the cached size (a fresh or returned cursor has row −1 and
  size 0). Pooled cursors carry their pool slot; returning clears the slot's bit and, for a world query, decrements
  the world's open count, once.
- **`Store.read(Cursor, C)`**, abstract. `checkStructural()` now also throws while a cursor opened between ticks is
  open (through `StoreSupport.frozen()`, below), with a message naming `world.commands()`.
- **`World`**: `query(Aspect)` and `commands()`. The structural calls throw while frozen; the message says whether
  a tick or an open cursor froze it.
- **`EngineConfig`**: `cursorPoolDepth(int)` returns a copy (IAE unless 1–32), `cursorPoolDepth()` reads it (default
  4). `defaults()` still returns one shared instance.

`Query`, `Cursor` and `Commands` are created by the engine through `ApiAccess` bridges, as Milestone 2's `Commands`
is; `Cursors` and `Queries` reach the state through the same bridges. Each bridge call is a static field read and a
monomorphic interface call, inlined by C2.

### SPI (`be.imgn.ecs.spi`)

- **`Columns`**: the typed accessors of `Table`, over an `Object[]` of arrays it owns; package-private constructor.
- **`Table`**: its column arrays move into a `Columns` field; `grow()` and `trim()` build a new holder (`trim()`
  only when the capacity changes). `floats(column)` and the other accessors read through the holder; the row
  copies (`moveRow`, `swapRemove`, `copyComponent`, `copyCell`, `clear`) load the holder's array once per call.
  `columns()` returns the holder. Engine-only `matches(long[] all, long[] none, long @Nullable [] any)`: every
  component of `all`, none of `none`, and, when `any` is not `null`, one of `any`; it replaces `containsAll`.
- **`Cursors`**, **`Queries`**: final, static methods of the contract.
- **`EngineContext.query`**, **`SystemInfo`** additions: as in the contract.
- **`StoreSupport`**: `boolean frozen()`, true while the world ticks or a cursor opened between ticks is open.

### Internal (`be.imgn.ecs.internal`)

- **`Matching`**, owned by the world: the `Tables` listener (replacing the engine's). It holds the registered
  matchers (each its three masks and what to do with a matching table: a system's `addTable`, a query's table
  list); registering a matcher tests every existing table, and every table created later is tested against every
  matcher, once. Systems register at engine build, world queries at `world.query`, parameter queries at
  `EngineContext.query`.
- **`QueryState`**: the matched tables (`Table[]`, count), `boolean[] matches` indexed by table id (grown as tables
  are created, so `contains` needs no bounds branch), the pool (`Cursor[]` of the configured depth, created with the
  query, and the `int` in-use mask), `usable`, `parameter`, and the world. `count()` sums the matched tables' sizes;
  `contains` decodes the handle, checks it is alive, and reads `matches[record's table]`.
- **Aspect resolution**: a `world.query` aspect resolves each class as `World.has` does (IAE for a non-component or a
  class that is not a component type itself), then IAE when it has no requirement (`all` and `any` empty) or is
  impossible (a class in `all` and `none`, or every `any` class in `none`). `EngineContext.query` and system masks
  resolve binary names, failing engine build with ISE naming the member and the component.
- **`WorldImpl`**:
  - `int openCursors`; `frozen()` = `ticking || openCursors != 0`. The structural calls (`create`, `destroy`, both
    `add`s, `remove`, `trim`) and the immediate store calls check it.
  - `query(Aspect)` throws ISE during a tick, builds and registers a `QueryState`.
  - `commands()` throws ISE during a tick; returns the world's own `CommandBuffer` view, created with the world.
  - Opening a cursor between ticks: `openCursors++`, and when it goes from 0 to 1, the world buffer's recording flag
    is set. Returning one: `openCursors--`, and when it reaches 0, the flag is cleared and the buffer applied
    (`Flusher` over that one buffer); if applying throws, the buffer is discarded and the throwable propagates from
    the `next()` or `close()` that returned the cursor, which stays returned.
- **`EngineImpl`**: system masks from `SystemInfo.all/none/any`, through `Matching`; `Context.query`. A parameter
  query has `parameter` set and starts unusable.
- **`SystemGroupImpl.tick`**: after the delta and running-tick checks, ISE while a cursor is open.

### Unit tests

The milestone's runtime unit tests, in `ecs/src/test`, over the hand-written components, descriptors and stores of
Milestone 2 (each test store gains `read(Cursor, C)` written as the generated one), and hand-written
`GeneratedSystem`s for the in-tick tests (including a system with a `Query` parameter written as the generated loop).

## Step 2: processor (`ecs-processor`)

- **Aspect model**: per system method, the union of `@With`, `@Without`, `@WithAny` and every annotation
  meta-annotated `@AspectAnnotation` (`ProcessingContext.annotationsAnnotatedWith`, `AnnotationReader.types`), plus
  the non-`@Nullable` component parameters in `all`; per `Query` parameter, the same from its own annotations.
- **Parameters**: `Query` becomes a parameter kind (`QueryParameter`, its aspect); a component parameter records
  whether it is `@Nullable` (jspecify, read as a type annotation of the parameter as Milestone 1 does).
- **Checks**: every compile error the milestone's test requirements list, each on the element the milestone names
  (method, parameter or annotation), with a message that says what to change. The "no component parameter" check is
  relaxed to "no component parameter and no requirement". Aspect annotations on a method that is not a system, or on
  a parameter that is not a `Query`, are reported by the host step, which claims `@With`, `@Without`, `@WithAny` and
  the `@AspectAnnotation` meta-annotation.
- **Generation**: the system loop, the store's `read(Cursor, C)`, `$C$$Impl.$attach(Columns, int)` and `$copyTo`,
  and the contribution, as in the contract.
- **Tests**: the milestone's processor tests, in `ecs-processor/src/test`, with the runtime types declared in the
  test sources, as Milestones 1 and 2 do; the reusable aspect from a class file through a separate compilation, as
  `SeparateCompilationTest` does.

## Step 3: end to end (`ecs-tests`)

- `Hazards` (`hurt`, `think`, `bury`), `Drift` and `Combat` with `Brain`, `Hitbox`, `Temperature`, `Burning`,
  `Poisoned` and `Dead`, all in `@Simulation`, with exact results over matching and non-matching tables.
- The writable `@Nullable` component of each shape; the `break` leak test over 10,000 ticks; nested pooled loops; the
  between-ticks example.
- Compile-error tests that need the runtime.
- `ZeroAllocationTest` extended with the milestone's workloads, counted per thread, exactly 0 bytes.

## Step 4: benchmarks (`ecs-benchmarks`)

- **New:** `AspectFilterBenchmark`, `OptionalComponentBenchmark`, `QueryBenchmark` (`scan`, `pairs`),
  `QueryLookupBenchmark` and `CursorScanBenchmark`, with the milestone's workloads, methods, baselines and
  thresholds, each with its allocation test in `src/test`.
- **The report tool** learns the new ratios and thresholds; `pairs` is reported without a threshold, flagged when
  below 0.50.
- **Non-regression:** `WorldChurnBenchmark` and `CommandsBenchmark` run on the build before this milestone
  (`ecs-design` at the merge base) and after, same machine and settings: after / before ≥ 0.95. Milestones 1 and 2's
  gates are re-run, since `Columns` adds a load to every table's attach and row copy.
- **Full run:** the same machine and JMH settings as Milestone 2. Results go to `docs/benchmarks/milestone-3.md`.

## Step 5: records

- `docs/benchmarks/milestone-3.md`, `docs/PROGRESS.md` at the code gate.
- [DECISIONS.md](../DECISIONS.md): the decisions below that the existing records do not cover.
- The milestone's API sketch amended where the code differs.

## Decisions taken by this plan

1. **Cursor state lives in `Cursor`**, not behind a delegate, so `next()` is an increment and a compare on its own
   fields; `Query`, `Cursor`, `Cursors` and `Queries` reach engine state through `ApiAccess` bridges.
2. **Store cursor reads go through a `$C$$Impl` view**: `$attach(Columns, int)` on a holder change, `$row`, then
   `$copyTo`; the view holds the typed arrays, so the store needs no per-component array fields and the copy reuses
   the flyweight's member code.
3. **One `Matching` registry** in the world tests tables for systems and queries alike, replacing the engine's table
   listener, so world queries built after engine build are matched by the same code.
4. **The aspect arrays are inline in the contribution's `new SystemInfo(...)`**, not constants of the system class:
   the contribution already builds `SystemInfo` there, and the arrays are read once, at engine build.
5. **Applying `world.commands()` at the last return** discards the buffer if it throws, as a failed tick does, and
   the throwable propagates from the call that returned the cursor.
6. **`StoreSupport.frozen()`** joins `ticking()`: `checkAccess` keeps testing the tick alone, `checkStructural` tests
   both.

### Decisions taken during implementation

7. **`SystemInfo.withAspect(all, none, any)`** replaces the contract's nine-parameter constructor, which breaks
   Checkstyle's `ParameterNumber`; the contribution writes it inline, only when the aspect differs from the component
   parameters ([aspect-matching](../decisions/aspect-matching.md)).
8. **No separate `Matching` class** (decision 3): `Tables` keeps several listeners, the engine's system matcher and
   one per `QueryState`, with the same once-per-table behaviour.
9. **`Aspect.required()`, `excluded()` and `alternatives()`** expose the sets `World.query` resolves.
10. **A system's aspect may have no requirement at run time** (the processor refuses it); queries may not.
11. **The `world.commands()` buffer is created on its first call**, not with the world, so buffer ids start as before.
12. **A `Query` parameter's cursor is valid only within its call**: the one-store reset leaves cursors untouched, and
    usability is checked when a cursor opens or enters a table ([query-cursors](../decisions/query-cursors.md)).
13. **Engine build checks every component of `SystemInfo.components()`**, `@Nullable` ones included (review M1).
14. **A host whose reusable aspect names an unresolved class waits for a later round**, and is reported on each
    annotation use if the class never resolves (review M2).
15. **A `@Nullable` tag parameter gets the tag-parameter error** before any aspect check (review m2).
16. **The cursor thresholds are set from the measurement**: `QueryBenchmark` `SCAN` ≥ 0.10 and `CursorScanBenchmark`
    ≥ 0.20; `PAIRS` (0.10) keeps the single-entry store cache, a per-cursor cache being estimated at 0.14
    ([benchmark-criteria](../decisions/benchmark-criteria.md)).
17. **`drift` and the test-only query systems run in their own groups** in `ecs-tests`, so they do not change what
    the existing exact tests of `@Simulation` assert.

## Exit

- `./mvnw clean verify` passes from a local repository holding no `be.imgn.ecs` artifact.
- Every test the milestone lists passes; every processor check has its compile-error test.
- Every allocation test reads exactly 0 bytes.
- Every benchmark meets its threshold, `pairs` is reported, and Milestones 1 and 2's gates still hold.
- An implementation review by a separate agent, its blockers and majors fixed, then the code gate.
