# Milestone 2: Structural changes, stores and tags

Systems change the world's structure safely during a tick through columnar `Commands` buffers, reach any entity's
components through generated typed stores, and use tags. The world's structure is frozen while a tick runs.

## Scope

1. **`Commands`** (§7.3, [deferred-commands](../decisions/deferred-commands.md)): `create` and `destroy` on the
   buffer, adds and removes through stores; preallocated columnar buffers (per component one typed array per property,
   plus operation arrays) that grow by doubling and keep their capacity; one buffer per system. Reference cells of a
   buffer are cleared when it is applied or discarded, so it retains no garbage. A buffer records only while its
   owner runs: the engine sets the buffer's `recording` flag right before its system's run and clears it right after
   (also when the run throws), and every recording call (`create`, `destroy`, the store operations taking `Commands`,
   later `activate`, `deactivate` and `spawn`) reads that flag first, one compare per call, and throws
   `IllegalStateException` when it is clear. A buffer retained by its host and used by another system, of this group
   or another, or between ticks, is refused before anything is recorded. Milestone 3's `world.commands()` buffer has
   its flag set while a cursor opened between ticks is open, Milestone 8's observer buffers while their observer runs,
   Milestone 11's chunk buffers while their chunk runs; Milestone 11's inert per-participant buffer never.
2. **Provisional handles** (§7.3): `commands.create()` returns bit 63 set, a 31-bit buffer id and a 32-bit sequence
   number. Sequences never reset; each buffer records the sequence range of the current flush, and a provisional handle
   outside its buffer's range is rejected (IAE), so one kept past its flush is detected. A buffer's next range opens
   when its range is reset (at its creation, at the end of a flush and at a discard; scope item 3), starting at its next
   sequence; if fewer than 2^31 sequences are left under its id then, the buffer takes a fresh id there (the old one is
   retired), so a range never spans two ids and a `create` never changes the id. A range holds at most 2^31 − 1
   creates (the length limit of its resolution array; ISE beyond); exhausting the ids throws ISE. `Store` and `World`
   reject provisional handles.
3. **Applying** (§7.3): at the end of the group tick, buffers in system order (the defined order of Milestone 1), then
   record order; adds are a row move plus one `System.arraycopy` per property column from the buffer, with no per-type
   code; provisional handles resolved to real handles created in buffer order: each buffer resolves through a `long[]`
   indexed by sequence minus the start of its flush range. **Resolution rule**, for every kind of buffer (systems',
   Milestone 3's `world.commands()`, observers' in 8, chunks' in 11) and every provisional operand (a target of
   `destroy` or of a store operation; from Milestone 9 an `@EntityRef` value; Milestone 10's spawns count as creates):
   at a flush, a provisional handle is accepted only if the buffer that created it has already been applied in this
   flush, or is the buffer being applied and created it earlier in record order. Each buffer keeps its apply position,
   the number of its creates applied in the current flush (zero until the flush reaches it, kept across Milestone 8's
   passes), so the test is one unsigned compare per provisional operand: its sequence offset below that position.
   Anything else throws `IllegalStateException`, never reading a slot left from an earlier flush. All provisional
   operands of one operation (its target and, from Milestone 9, its `@EntityRef` values) are checked before the
   operation changes anything, so a throwing flush never leaves an operation half applied. A buffer's range, resolution
   array and apply position live and reset together: applying the buffer (in any of Milestone 8's passes) closes none of
   them; all three are reset at the end of the flush, after its last pass, and when the buffer is discarded, including a
   buffer partly applied by a flush that throws. Here systems run in the order their buffers are applied and a buffer
   records only while its system runs (scope item 1), so a handle that passed the record-time range check always passes;
   observers (Milestone 8) and chunks and concurrent systems (Milestone 11) run in another order than their buffers
   apply, and the rule turns a misuse there into an exception.
4. **`@Flush`** (§7.3, §10.3): everything recorded so far is applied right after the annotated system.
5. **Frozen structure** (§7.3): `World.create`, `destroy`, `add`, `remove`, `store` and `trim` throw
   `IllegalStateException` during a tick, as does any use of a store obtained from `world.store(...)`. The immediate
   structural operations (`add(entity)`, `remove(entity)`) exist only on stores the world owns, and behave like
   structural `World` calls: legal only between ticks, ISE during any tick (one check of the world's in-tick flag, off
   the hot path); on a system-parameter store they always throw ISE. `get` and `has` are not structural; a
   system-parameter store hands out a writable view only during its owner's run (scope item 6).
6. **Typed stores** (§4.1, §7.3, [typed-stores](../decisions/typed-stores.md),
   [accessor-components](../decisions/accessor-components.md)): `Store<C>` and the generated final `$C$$Store` (`get`
   by handle, `has`, `add`/`remove` through `Commands`, and, on world-owned stores, immediate `add`/`remove` between
   ticks); `Store<C>` and `@Read Store<C>` system parameters; `world.store(C.class)` between ticks. Each store owns one
   `$C$$View` and one `$C$$ReadView`, re-pointed by every call, so a view a store returns is valid until the next call
   on that store or, between ticks, the next structural change; a view from a world-owned store is also valid at most
   until the next tick starts. `get` returns the read view on a `@Read` store, and on a store received as a system
   parameter outside its owner's run; its owner is its system's buffer, and `get` reads that buffer's `recording` flag
   (scope item 1), one compare per call. Recording (`add`/`remove` through `Commands`) is structural, not a column
   write: a `@Read` store records too, and a recorded add returns the writable `$C$$View` on the buffer slot, whatever
   the store's access. A store with an owner records only into its owner's buffer (`commands == owner`, one reference
   compare, ISE otherwise, before anything is recorded), so a store retained by its host cannot record into another
   system's buffer. A store retained by its host and used by another system, of this group or another, or between
   ticks, thus reads but can neither write nor record. Code between ticks writes through `world.store(...)`. A
   writable view kept past its owner's run, or a world-owned store's view kept into a tick, is a documented misuse,
   unchecked on the hot path: every write through a view obtained as specified happens inside its owner's run or
   between ticks through a world-owned store, which Milestone 7's stamps rely on.
7. **Adding a present component** (§7.3, §7.12): replaces its value in place, without a table move, with the added
   value: the defaults, then whatever is set through the returned view (not the previous values); a present tag is a
   no-op. Applies to `World.add` (whose Milestone 1 "IAE if present" becomes this replacement, replacing that test),
   world-owned store adds between ticks and command adds at a flush. Two recorded adds of one component on one entity
   in one flush apply in order, so the second replaces the first wholesale.
8. **Tags** (§3.2, §7.13): `@Component` interfaces without properties; no columns; legal as `Store<Tag>`, rejected as
   component parameters; `world.add(entity, Tag.class)`.
9. **Failure semantics** (§4.3): a throwing system stops the tick; buffers recorded since the last flush are
   discarded (their flush ranges closed, so their provisional handles are stale); what an earlier `@Flush` applied
   stays applied; the in-tick state is reset; the throwable propagates. A flush that throws (the resolution rule of
   scope item 3) stops the tick the same way: the operations it applied stay applied, the rest is discarded.
10. **`World.trim()`** (§6 capacity): shrinks column capacities between ticks, never drops a table.
11. **Processor** (§3.2, §7.3): `$C$$Store` generation for every component; tags accepted by the component step;
    `Commands`, `Store<C>`, `@Read Store<C>` and `@Flush` accepted by the host step. Checks (compile errors): a tag as
    a component parameter; `@Defaults` on a tag; `Store` raw, with a wildcard or with a non-component argument;
    `Store<C>` whose `C` comes from another compilation without `$C$$Store`; `Store<C>` twice for one `C` (a
    `@Read Store<C>` beside a `Store<C>` counts as twice); `Commands` twice; `@Read` on `Commands`; `@Flush` on a
    method that is not a system; a system whose only parameters are `Commands` or stores (no component parameter,
    until Milestone 4). A writable `C` beside a writable `Store<C>` is legal: both write the columns directly
    (§7.3 values).

## Non-goals

- Remapping provisional handles inside `@EntityRef` columns: Milestone 9. Until then a provisional handle stored in a
  component property stays provisional (documented).
- `Query`, cursors, `Store.get(cursor)`, `world.commands()` and freezing by open cursors: Milestone 3.
- `Commands` in no-entity systems (they arrive in Milestone 4); `@Flush` as a barrier node of the group graph:
  Milestone 4 (here it is a point in the sequential order). `@Flush` on standalone systems and
  `commands.activate`/`deactivate`: Milestone 5.
- Store change stamps: Milestone 7, which adds `$C$$TrackedView` to writable stores, chosen per table by `get`
  (views on buffer slots never stamp). Observers fired by commands, store calls from observers and observer rounds of
  immediate store calls: Milestone 8. `commands.spawn`: Milestone 10.
- Per-worker buffers, chunk-ordered merging, access declarations of stores for scheduling: Milestone 11.

## Modules

- **`ecs-processor`**: generates `$C$$Store` for every component; the component step accepts tags; the host step
  accepts `Commands`, `Store<C>` and `@Flush`, with the checks of scope item 11.
- **`ecs`**: `Commands`, `Store<C>`, `@Flush`, buffer application, the in-tick guards, tags, `World.trim()`;
  `be.imgn.ecs.spi` gains `StoreSupport` and the `EngineContext` additions below.
- **`ecs-tests`**: end-to-end and compile-error tests; `ZeroAllocationTest` extended.
- **`ecs-benchmarks`**: the benchmarks below.
- No POM change.

## API sketch

```java
// be.imgn.ecs
public final class Commands {                        // final: every call site monomorphic
    // every recording call: ISE unless the buffer's owner is running (scope item 1)
    public long create();                            // provisional handle, real after the flush
    public void destroy(long entity);                // IAE: real handle not alive, or provisional outside its range
}

public abstract class Store<C> {                     // one generated final subclass per component
    // owner: the buffer of the system the store is handed to; null for a world-owned store (world.store)
    protected Store(StoreSupport support, int componentId, boolean readOnly, @Nullable Commands owner);
    protected final void checkAccess();              // ISE: world-owned store during a tick
    protected final boolean ownerRunning();          // a parameter store's owner is recording (or no owner)
    protected final void checkRecording(Commands commands);  // ISE: commands is not the owner (stores with an
                                                     // owner), or its buffer is not recording
    protected final void checkImmediate();           // ISE: a store with an owner, or during a tick (and, from
                                                     // Milestone 8, in an observer)

    // the store's view on the row, valid until the next call on this store (between ticks, also until the next
    // structural change; a world-owned store's, at most until the next tick): the read view on a @Read store, or
    // outside the owner's run; IAE: provisional, not alive, or lacks C
    public abstract C get(long entity);
    public abstract boolean has(long entity);        // false for a dead or stale handle; IAE if provisional
    // recorded, also on a @Read store; returns the writable view on the buffered values, which start at the defaults
    // (a tag's view has no property); IAE: real handle not alive when recorded, or provisional outside its range;
    // ISE: checkRecording
    public abstract C add(Commands commands, long entity);
    public abstract void remove(Commands commands, long entity);
    // immediate, structural, world-owned stores only, between ticks (scope item 5); IAE: not alive or provisional;
    // ISE: checkImmediate (always on a store handed to a system)
    public abstract C add(long entity);              // a view on the row, holding the defaults; present: replaced
    public abstract void remove(long entity);        // absent: no effect
}

@Target(METHOD) public @interface Flush {}

public interface World {
    // Milestone 1 methods; add(long, Class<C>) now replaces a present component and accepts a tag
    <C> Store<C> store(Class<C> component);          // between ticks; the instance throws if used in a tick;
                                                     // the same instance on every call; IAE if not a component
    void trim();                                     // between ticks
}

// be.imgn.ecs.spi (generated code only)
public final class StoreSupport {                    // one per world, shared by its stores
    public long locate(long entity);                 // one decode and check: table id << 32 | row;
                                                     // IAE: provisional, dead or stale
    public Table table(int tableId);                 // unchecked: the id comes from locate
    public long add(long entity, int componentId);   // immediate: moves (or keeps a present row) and copies the
                                                     // defaults row in; returns table id << 32 | row, as locate
    public void remove(long entity, int componentId);
    // recording (ISE unless the buffer is recording; the store checks its owner first):
    public int record(Commands commands, long entity, int componentId);      // an add, its values set to the
                                                                             // defaults; returns its buffer slot
    public Table buffer(Commands commands, int componentId);                 // the buffer's columns for C
    public void recordRemove(Commands commands, long entity, int componentId);
    // Milestone 7 adds counter() and advance(); Milestone 9 checkReference, addRelation, firstSource, nextSource
}
public interface EngineContext {                     // Milestone 1 methods, plus:
    StoreSupport stores();
    Commands commands(MemberInfo member);            // the member's buffer: a system's applied in system order
}                                                    // (an observer's, Milestone 8, in observer order)
public final class Table {                            // Milestone 1 methods, plus:
    public boolean has(int componentId);              // the table's component set contains it (tags included)
}
public abstract class ComponentDescriptor {          // Milestone 1 methods, plus:
    public abstract Store<?> newStore(StoreSupport support, int componentId);  // world-owned, for world.store
}
public final class SystemInfo {                      // Milestone 1 constructor kept; plus:
    public SystemInfo(String host, String method, int declarationIndex, String group, boolean flush,
                      String... components);
    public boolean flush();                          // the method is annotated @Flush
}
```

Every add starts from the component's defaults row (Milestone 1): a store or world add copies it into the row, a
recorded add into its buffer slot, so a value set through the returned view replaces the default it covers and the
rest stay at their defaults. A tag has no columns: its view has no property and its add only moves the entity. A
buffer's columns for a component are laid out like a one-component `Table`, so the store's `$C$$View` attaches to
them as to any table, and the flush copies them with `System.arraycopy`. Operations applied at a flush skip an entity
that is no longer alive (destroyed earlier in the same flush); removing an absent component is a no-op everywhere.

**`world.store(Class<C>)`** maps a `Class<C>` to the `Store<?>` the descriptor creates and returns it as `Store<C>`:
the one unchecked conversion in the runtime, through a single private helper annotated
`@SuppressWarnings("unchecked")` whose comment states the invariant (the descriptor of `C` creates a `Store<C>`).
Approved by the owner at the Phase 2 milestones gate on condition that it is not user-facing: it appears in no public
signature or Javadoc, and callers receive `Store<C>` with no cast or suppression of their own
([typed-stores](../decisions/typed-stores.md)).

**Generated:** `$C$$Store` (public final, in the component's package, extends `Store<C>`, holding its `$C$$View` and
`$C$$ReadView`; `get` decodes and validates the handle once, through `locate`, tests presence with `Table.has`,
attaches the chosen view to the row's table and re-points it at the row; the adds attach the `$C$$View` to the new row
or to the buffer slot. Every attach goes through `ComponentView.attachView`, so Milestone 3's per-view record of the
attached column holder sees every attach, whichever path made it). The generated contribution
`$Host$$Systems` takes the system's buffer from `context.commands(info)`, creates one store per system parameter,
`new $C$$Store(context.stores(), id, readOnly, commands)` (the buffer as the store's owner), and passes both to the
generated system's constructor, which passes them straight to the host call. The contribution records `@Flush` as
the `flush` flag of the system's `SystemInfo`; the engine applies the buffers after a system whose flag is set
(Milestone 4 makes it a barrier node from the same flag). `world.store(...)` creates one world-owned store per
component through `ComponentDescriptor.newStore`.

## Usage examples

All examples use the `@Simulation` group and the components of Milestone 1, plus these:

```java
@Component
public interface Health {
    int points();
    void points(int points);
}

@Component
public interface Portal {
    float x();
    void x(float x);
    float y();
    void y(float y);
}
```

Tags:

```java
@Component
public interface Enemy {}             // no properties: a tag

@Component
public interface Frozen {}
```

Structural changes during a tick, with a provisional handle used again in the same buffer. `Decay` runs before
`Respawn` (host binary name order); with points spread over 1–100 and reset to 100, 1 % of the entities respawn every
tick:

```java
public final class Decay {
    @Simulation
    void decay(Health health) { health.points(health.points() - 1); }
}

public final class Respawn {
    @Simulation
    void respawn(@Read Health current, @EntityId long entity, Commands commands,
                 Store<Position> positions, Store<Health> healths, Store<Enemy> enemies) {
        if (current.points() <= 0) {
            commands.destroy(entity);
            long fresh = commands.create();              // provisional until the end of the tick
            positions.add(commands, fresh);              // the defaults: (0, 0)
            healths.add(commands, fresh).points(100);    // set through a view on the buffered values
            enemies.add(commands, fresh);                // a tag
        }
    }
}
```

Random access through stores, and a flush point:

```java
public final class Chase {
    @Simulation
    void chase(Position position, @Read Target target, @Read Store<Position> positions) {
        if (positions.has(target.entity())) {
            var goal = positions.get(target.entity());   // the store's read view, valid until its next call
            position.translate((goal.x() - position.x()) * 0.1f, (goal.y() - position.y()) * 0.1f);
        }
    }
}

public final class Reinforcements {
    @Simulation
    @Flush                                // entities recorded up to here exist for the systems after this one
    void arrive(@Read Portal portal, Commands commands, Store<Position> positions) {
        var at = positions.add(commands, commands.create());
        at.x(portal.x());
        at.y(portal.y());
    }
}
```

Between ticks, through typed stores (allocation-free in steady state) or the generic calls:

```java
var positions = world.store(Position.class);     // once, at setup
long entity = world.create();
positions.add(entity).x(3);                      // immediate: (3, 0)
positions.add(entity).y(4);                      // present: replaced in place by the defaults, then y: (0, 4)
positions.get(entity).x(5);                      // a write: (5, 4)
world.add(entity, Enemy.class);                  // a tag
var frozen = world.store(Frozen.class);
if (!frozen.has(entity)) { frozen.add(entity); } // a tag through its store
frozen.remove(entity);                           // immediate removal
simulation.tick(delta);                          // a system calling `positions` in this tick would get an ISE
world.trim();                                    // after unloading a level
```

Compile errors:

```java
public final class Doubtful {
    @Simulation
    void b(Enemy enemy) {}                             // error: Enemy is a tag; use Store<Enemy>
    @Simulation
    void c(Position p, Store<String> s) {}             // error: String is not a component
}
```

## Dependencies

- **Milestone 1**: descriptors, views and defaults rows, archetype tables and cached transitions, entity records and
  handles, `World`, generated systems and contributions with `MemberInfo`, `SystemInfo` and `EngineContext`, groups
  and their defined order, `tick` with its re-entrancy and failure rules, the JMH harness, `ZeroAllocationTest` and
  `BenchmarkAllocationTest`.

## Prerequisites from gaia and inject

**Used, present in the published jars.** Everything Milestone 1 uses.

**Missing.** None.

## Test requirements

- **Processor**: generated `$C$$Store` for a data component, for a component with every column kind and for a tag;
  generated systems with `Commands`, `Store<C>` and `@Read Store<C>` parameters; all compile with no warning under
  `-Xlint:all,-processing -Werror`. Tags accepted by the component step (an interface without properties): this
  replaces Milestone 1's "no property" compile-error test. A writable `C` beside a writable `Store<C>` compiles with no
  diagnostic. A compile-error test, with message and line, for each check of scope item 11 (`Store<C>` twice covers
  `@Read Store<C>` beside `Store<C>`).
- **Runtime unit tests** (`ecs`): provisional handle layout (bit 63, buffer id, sequence), uniqueness across buffers,
  rejection by `Store` and `World`; sequences continuing across flushes; a buffer whose range opens with fewer than 2^31
  sequences left (set through a package-private hook) takes a fresh id and its handles resolve; id exhaustion (set
  through the same hook) throws ISE; a stale provisional handle (kept from the previous tick, or from a discarded
  buffer) rejected with IAE; buffer growth keeps capacity; buffer reference cells null after apply and after discard;
  apply order (system order, then record order); a provisional handle created in one buffer and used in a later one; the
  resolution rule, through a package-private hook applying two buffers in reverse order: an operand created by the
  buffer applied second throws ISE at the flush, the live entity whose real handle the stale slot of an earlier flush
  holds is untouched, and the operations applied before stay applied; the rest is discarded: the failing buffer's later
  operations and the later buffers' are not applied, their reference cells are null, their provisional handles are stale
  (IAE when used next tick), the in-tick state is reset, and the next tick runs normally with reset apply positions (a
  reverse-order apply through the hook again throws ISE rather than reading a slot); create then destroy of the same
  provisional handle in one buffer; ops on an entity destroyed earlier in the flush are skipped; replacement of a
  present component without a table move (same table, same row), properties not set through the view back at their
  defaults, on each path (`World.add`, a world-owned store's immediate add, a command add at a flush; this replaces
  Milestone 1's "IAE if present" test), with two recorded adds of one component on one entity in one buffer (the second
  replaces the first wholesale) and an add recorded for a component added earlier in the same flush; present tag add is
  a no-op; absent remove is a no-op; a recorded add holds the defaults plus the values set through its view before the
  next call on its store, set values applied at the flush (with `@Defaults` and without); two recorded adds through one
  store, each view used before the next add; a buffer that grows between two adds keeps the first add's values; `remove`
  through `Commands`; `Commands.destroy` and recording adds on a dead real handle throw IAE; `Store.get` throws IAE on a
  dead, provisional or `C`-less entity; `has` false for a stale handle; `get` on a tag store returns a view with no
  property; the view `get` returns is re-pointed by the next call on the store; a `@Read` store's view throws
  `UnsupportedOperationException` on a setter and leaves the row unchanged; a `@Read` store records adds and removes,
  its recorded add returning a writable view on the buffer slot while its `get` view still throws on setters; a writable
  store kept by system A and used for recording by a later system B with B's buffer throws ISE, records nothing and
  leaves the world unchanged after the flush; a buffer retained by its host refused (ISE, nothing recorded, the world
  unchanged after the flush) for `create`, `destroy` and each store recording when used by a later system of the same
  group, by a system of another group and between ticks, its own system recording normally on the next tick, also after
  its run threw; every guarded `World` call and every world-store call throws during a tick and works after it; a
  writable store parameter retained by its host returns its read view (setters throw `UnsupportedOperationException`,
  the row unchanged) when used by a later system of the same group, by a system of another group and between ticks,
  while reads and `has` work there, its own system writing normally on the next tick, also after its run threw;
  `world.add(entity, Class)` IAE for a dead, provisional or non-component argument; `world.store` IAE for a
  non-component and the same instance on every call; immediate `add`/`remove` on a system-parameter store (writable and
  `@Read`) throws ISE during a tick and between ticks through the retained store, and on a world-owned store works
  between ticks and throws during a tick; `trim` keeps tables and system matches and steady state afterwards; tag tables
  have no columns.
- **End-to-end** (`ecs-tests`): decay, respawn and chase as above with exact results; a system writing the current
  entity's component through both its parameter and a writable store sees each write at once; a `@Flush` system makes
  entities visible to later systems of the same tick, and without it they appear only after the tick; a system
  throwing after others recorded: their buffers are discarded, values written stay written, what a preceding `@Flush`
  applied stays, the next tick runs normally; a system recording through stores after a `@Flush` sees the earlier
  flush's real handles; a provisional handle stored in a component and used in the next tick is rejected with IAE.
- **`ZeroAllocationTest`** extended: decay and respawn over points spread on 1–100 (1 % of the entities destroyed and
  recreated per tick with two adds and a tag), a chase system reading through `@Read Store<Position>`, a `@Flush` in
  the group; between ticks, typed-store adds (values set through the views) and removes, replacing adds, `get` writes
  and `world.add(entity, Enemy.class)`. Exactly 0 bytes after warm-up; `trim` is called before the warm-up, not during
  the measurement.

## Acceptance criteria

### Functional

- `./mvnw verify` passes, with every processor check covered by its compile-error test.
- The failure semantics of §4.3 hold as tested above; no structural `World` or store call succeeds during a tick.

### Performance

Harness rules of Milestone 1. Ratios are `library` / `accessorBaseline`; `library` / `idiomaticBaseline` reported.

- **`CommandsBenchmark`**: `move`, `decay` and `respawn` over 100k entities, points spread over 1–100 (1 %) or 1–10 (10
  %) and reset to the top of the range, so 1 % or 10 % of the entities are destroyed and recreated per tick with two
  adds (`Position`, `Health`) and a tag. The accessor baseline runs the same view loops, then applies the same changes
  to hand-written arrays of the same layout (entity records, swap-remove, column append; each add copies a hand-written
  defaults row into a hand-written columnar buffer and sets its values through a hand-written view before the table
  copy, as the library does) with the library's transition sequence: create into the empty table, then one move per add
  and per tag, each with its column lookups. The idiomatic baseline appends each recreated entity straight into its
  final table. Threshold ≥ 0.80 at 1 %, ≥ 0.60 at 10 %.
- **`StoreAccessBenchmark`**: 100k / 1M entities, each reading a random other entity's `Position` through
  `@Read Store<Position>` and writing its own component. Accessor baseline: the same handle decoding, generation
  check and record lookup (once per read, as `locate` does), view attachment to the row's table and re-pointing,
  hand-written; idiomatic: direct row indexes into a single table's arrays. Threshold ≥ 0.90. A `writable` variant
  writes the other entity's `Position` through a writable `Store<Position>` (adding the owner-flag compare of `get`);
  same threshold.
- **`EmptyCommandsBenchmark`**: one engine with two groups of the 64 systems of `GroupOverheadBenchmark`. Method
  `library` ticks the group whose systems each also take a `Commands` and a `Store<Position>` they do not use, with
  one `@Flush` in the middle; method `withoutCommands` ticks the group of the same systems without them. The ratio
  includes setting and clearing each buffer's recording flag around its system. Threshold
  `library` / `withoutCommands` ≥ 0.95; `library` / `accessorBaseline` (as in `GroupOverheadBenchmark`) reported.
- **`WorldChurnBenchmark`** (extended): between ticks, 100k entities; per operation, destroy one, create one, two adds
  and a tag add, so both methods extend Milestone 1's workload (scores do not compare with Milestone 1's report).
  Method `generic` (`world.add` plus `world.add(entity, Enemy.class)`) and method `typed` (world stores), each setting
  one property through each returned view. Threshold `typed` / `generic` ≥ 0.95, typed never slower beyond noise: it
  skips one class lookup and a checked cast inside a
  destroy, a create and several row moves, a difference below the harness's resolution; the ratio is reported.

Every method above except the baselines joins `BenchmarkAllocationTest` (exactly 0 bytes per operation): `library`
everywhere, `withoutCommands`, and `WorldChurnBenchmark`'s `generic` and `typed`; `gc.alloc.rate.norm` is reported.
`CommandsBenchmark` is the benchmark with entity churn of §8.1.
`World.trim()` allocates by design and is not on the hot path: it has no throughput criterion; its test shows that
steady state is allocation-free again after it.
