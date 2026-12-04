# Milestone 2: Structural changes, stores and tags

Systems change the world's structure safely during a tick through columnar `Commands` buffers, reach any entity's
components through generated typed stores, and use tags. The world's structure is frozen while a tick runs.

## Scope

1. **`Commands`** (§7.3, [deferred-commands](../decisions/deferred-commands.md)): `create` and `destroy` on the
   buffer, adds and removes through stores; preallocated columnar buffers (per component one typed array per stored
   member, plus operation arrays) that grow by doubling and keep their capacity; one buffer per system. Reference cells
   of a buffer are cleared when it is applied or discarded, so it retains no garbage. A buffer records only while its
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
   record order; adds are a row move plus one typed cell copy per column from the buffer (a switch on the column's
   kind), with no per-component-type code; a creation with the adds and removes recorded right after it on the same
   entity, or a run of adds and removes on one entity, moves the entity once, straight into the table the run ends
   in, through the same cached transitions; provisional handles resolved to real handles created in buffer order:
   each buffer resolves through a `long[]` indexed by sequence minus the start of its flush range. **Resolution rule**,
   for every kind of buffer (systems', Milestone 3's `world.commands()`, observers' in 8, chunks' in 11) and every
   provisional operand (a target of `destroy` or of a store operation; from Milestone 9 an `@EntityRef` value;
   Milestone 10's spawns count as creates):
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
5. **Frozen structure** (§7.3): `World.create`, `destroy`, both `add`s, `remove`, `store` and `trim` throw
   `IllegalStateException` during a tick, as does any use of a store obtained from `world.store(...)`. The immediate
   structural operations of every store (`add(entity, value)`, `add(entity)`, `remove(entity)`), system-parameter
   stores included, behave like structural `World` calls: legal only between ticks, ISE during any tick (one check of
   the world's in-tick flag, off the hot path). `read`, `write` and `has` are not structural; a system-parameter
   store's `write` is legal only during its owner's run (scope item 6).
6. **Typed stores** (§4.1, §7.3, [typed-stores](../decisions/typed-stores.md)): `Store<C>` and the generated final
   `$C$$Store` (`read`, `write`, `has`, `add`/`remove` through `Commands`, and immediate `add`/`remove` between
   ticks); `Store<C>` and `@Read Store<C>` system parameters; `world.store(C.class)` between ticks. A store received
   as a system parameter writes only while its owner runs, as its buffer records (scope item 1): its owner is its
   system's buffer, and `write` reads that buffer's `recording` flag first, one compare per call, and throws
   `IllegalStateException` when it is clear. A store retained by its host and written by another system, of this group
   or another, or between ticks, is refused before anything is written; `read` and `has` stay allowed, and so do the
   immediate structural calls between ticks (scope item 5). Code between ticks writes through `world.store(...)`.
   Every parameter-store write thus happens inside its owner's run, which Milestone 7's stamps rely on.
7. **Adding a present component** (§7.3, §7.12): overwrites its value in place, without a table move; a present tag is
   a no-op. Applies to `World.add` (whose Milestone 1 "IAE if present" becomes this overwrite), store adds between
   ticks and command adds at a flush.
8. **Tags** (§3.2, §7.13): components with no stored member (no stored field, no accessor pair): an empty interface,
   or a class or abstract class without stored fields; no columns; legal as `Store<Tag>`, rejected as component
   parameters; `world.add(entity, Tag.class)` and `world.add(entity, value)` with any instance of the tag type
   (`new Frozen()`, `world.newValue(Enemy.class)`). Records are not components (Milestone 1), so empty records are not
   tags.
9. **Failure semantics** (§4.3): a throwing system stops the tick; buffers recorded since the last flush are
   discarded (their flush ranges closed, so their provisional handles are stale); what an earlier `@Flush` applied
   stays applied; the in-tick state is reset; the throwable propagates. A flush that throws (the resolution rule of
   scope item 3) stops the tick the same way: the operations it applied stay applied, the rest is discarded.
10. **`World.trim()`** (§6 capacity): shrinks column capacities between ticks, never drops a table.
11. **Processor** (§3.2, §7.3): `$C$$Store` generation for every component; tags accepted by the component step;
    `Commands`, `Store<C>`, `@Read Store<C>` and `@Flush` accepted by the host step. Checks (compile errors): a tag as
    a component parameter; `Store` raw, with a wildcard or with a non-component argument;
    `Store<C>` whose `C` comes from another compilation without `$C$$Store`; `Store<C>` twice for one `C` (a
    `@Read Store<C>` beside a `Store<C>` counts as twice); `Commands` twice; `@Read` on `Commands`; `@Flush` on a
    method that is not a system; a system whose only parameters are `Commands` or stores (no component parameter,
    until Milestone 4). A writable `C` beside a writable `Store<C>`
    gives a note (`Diagnostic.Kind.NOTE`), never a warning, so `-Werror` builds pass (§7.3 values; documented): a
    store write to the current entity is overwritten by the parameter's write-back if `C` has fields, and mixes with
    the parameter's accessor writes otherwise.

## Non-goals

- Remapping provisional handles inside `@EntityRef` columns: Milestone 9. Until then a provisional handle stored in a
  component stays provisional (documented).
- `Query`, cursors, `Store.read(cursor, into)`, `world.commands()` and freezing by open cursors: Milestone 3.
- `Commands` in no-entity systems (they arrive in Milestone 4); `@Flush` as a barrier node of the group graph:
  Milestone 4 (here it is a point in the sequential order). `@Flush` on standalone systems and
  `commands.activate`/`deactivate`: Milestone 5.
- Store change stamps: Milestone 7. Observers fired by commands, store calls from observers and observer rounds of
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
    protected final void checkWritable();            // ISE: read-only (@Read) store
    protected final void checkOwnerRunning();        // ISE: parameter store whose owner's buffer is not recording
    protected final void checkStructural();          // ISE: during a tick (and, from Milestone 8, in an observer)

    public abstract void read(long entity, C into);  // IAE: provisional, not alive, or lacks C
    public abstract void write(long entity, C from); // immediate; ISE on a @Read store, and on a parameter store
                                                     // outside its owner's run (scope item 6); IAE as read
    public abstract boolean has(long entity);        // false for a dead or stale handle; IAE if provisional
    // recorded; IAE: real handle not alive when recorded, or provisional outside its range; ISE on a @Read store
    // or unless the buffer's owner is running
    public abstract void add(Commands commands, long entity, C value);   // value copied into the buffer now
    public abstract void add(Commands commands, long entity);            // a tag, or C's default values
    public abstract void remove(Commands commands, long entity);
    // immediate, structural: between ticks only (scope item 5); IAE: not alive or provisional; ISE on a @Read store
    public abstract void add(long entity, C value);  // present: overwritten in place
    public abstract void add(long entity);
    public abstract void remove(long entity);        // absent: no effect
}

@Retention(CLASS) @Target(METHOD) public @interface Flush {}

public interface World {
    // Milestone 1 methods; add(long, Object) now overwrites a present component and accepts a tag instance
    <C> Store<C> store(Class<C> component);          // between ticks; the instance throws if used in a tick;
                                                     // the same instance on every call; IAE if not a component
    void add(long entity, Class<?> component);       // a tag, or the component's default values; present: as
                                                     // add(long, Object); IAE: not alive, provisional, not a component
    void trim();                                     // between ticks
}

// be.imgn.ecs.spi (generated code only)
public abstract class StoreSupport {                 // one per world, shared by its stores; one implementation, the
    protected StoreSupport();                        // engine's (internal.StoreSupportImpl)
    public abstract long locate(long entity);        // one decode and check: table id << 32 | row;
                                                     // IAE: provisional, dead or stale
    public abstract Table table(int tableId);        // unchecked: the id comes from locate
    public abstract IllegalArgumentException missing(long entity, int componentId);  // "lacks C", for the caller
    public abstract boolean has(long entity, int componentId);  // false: dead or stale; IAE: provisional
    // recording (ISE unless the buffer's owner is running):
    public abstract Table record(Commands commands, long entity, int componentId);  // an add; returns the buffer's
                                                     // columns for C, the add in their last row
    public abstract void unrecord(Commands commands);  // drops the add just recorded, when its value copy threw
    public abstract void recordRemove(Commands commands, long entity, int componentId);
    public abstract Object defaults(int componentId);  // the component's default instance (Milestone 1); read only
    // immediate (IAE: not alive or provisional):
    public abstract void addValue(long entity, int componentId, Object value);  // present: overwritten in place;
                                                     // a throwing value copy leaves the entity as it was
    public abstract void addDefault(long entity, int componentId);
    public abstract void remove(long entity, int componentId);  // absent: no effect
    public abstract boolean ticking();               // a tick of the world's engine is running
    // Milestone 7 adds counter() and advance(); Milestone 9 checkReference, addRelation, firstSource, nextSource
}
public interface EngineContext {                     // Milestone 1 methods, plus:
    StoreSupport stores();
    int storeComponentId(MemberInfo member, String binaryName);  // a store's component; ISE if no descriptor
    Commands commands(MemberInfo member);            // the member's buffer: a system's applied in system order
}                                                    // (an observer's, Milestone 8, in observer order)
public abstract class ComponentDescriptor {          // Milestone 1 methods, plus:
    public abstract Store<?> newStore(StoreSupport support, int componentId);  // world-owned, for world.store
    public abstract void copyOut(Table table, int column, int row, Object into);  // the reverse of copyIn
}
public final class SystemInfo {                      // Milestone 1 constructor kept; plus:
    public SystemInfo(String host, String method, int declarationIndex, String group, boolean flush,
                      String... components);
    public boolean flush();                          // the method is annotated @Flush
}
```

A value-less add on a data component adds the defaults (§3.2): what the constructor produces, zeros for an interface's
accessors. They are copied from the component's default instance, the detached `$C$$Impl` the `World` creates per
descriptor when it is built (Milestone 1), so a value-less add allocates nothing: generated stores obtain it with
`StoreSupport.defaults(componentId)` and copy it with the value copy like any value, `world.add(entity, Class)` with the
descriptor's `copyIn`. The default instance is never handed out, so nothing writes to it. On a tag store, `read` and
`write` copy nothing after the presence check, so tags follow the same rules as components with no stored member. A
buffer's columns for a component are laid out like a one-component `Table`, so generated stores copy recorded values in
with the value copy and the flush copies them cell by cell, one typed copy per column. Operations applied at a flush
skip an entity that is no longer alive (destroyed earlier in the same flush); removing an absent component is a no-op
everywhere.

**`world.store(Class<C>)`** maps a `Class<C>` to the `Store<?>` the descriptor creates and returns it as `Store<C>`:
the one unchecked conversion in the runtime, through a single private helper annotated
`@SuppressWarnings("unchecked")` whose comment states the invariant (the descriptor of `C` creates a `Store<C>`).
Approved by the owner at the Phase 2 milestones gate on condition that it is not user-facing: it appears in no public
signature or Javadoc, and callers receive `Store<C>` with no cast or suppression of their own
([typed-stores](../decisions/typed-stores.md)).

**Generated:** `$C$$Store` (public final, in the component's package, extends `Store<C>`, so user call sites stay
monomorphic; values are copied in and out by the value copy (`$C$$Impl`'s `$copyIn`/`$copyOut`), which reads and writes
through the component's own members, reaching the fields it cannot reach directly through `VarHandle`s and the accessors
it cannot call directly through `MethodHandle`s, as in Milestone 1, so any instance of `C` works: a `world.newValue`
value, `new` on a class, or the user's own implementation of an interface; `read` and `write` decode and validate the
handle once, through `locate`). The generated contribution `$Host$$Systems` takes the system's buffer from
`context.commands(info)`, creates one store per system parameter, `new $C$$Store(context.stores(), id, readOnly,
commands)` (the buffer as the store's owner; `id` from `context.storeComponentId(info, C)`, which fails engine build
naming the system and `C` if `C` has no descriptor, as a component parameter does), and passes both to the generated
system's constructor, which passes them straight to the host call. The contribution records `@Flush` as the `flush`
flag of the system's `SystemInfo`; the engine applies the buffers after a system whose flag is set (Milestone 4 makes
it a barrier node from the same flag). `world.store(...)` creates one world-owned store per component through
`ComponentDescriptor.newStore`.

## Usage examples

All examples use the `@Simulation` group and the components of Milestone 1, plus these:

```java
@Component
public class Health { public int points; }    // fields

@Component
public interface Portal {                     // accessors
    float x();
    void x(float x);
    float y();
    void y(float y);
}
```

Tags:

```java
@Component
public interface Enemy {}             // nothing stored: a tag

@Component
public class Frozen {}                // a class without stored fields: a tag too
```

Structural changes during a tick, with a provisional handle used again in the same buffer. `Decay` runs before
`Respawn` (host binary name order); with points spread over 1–100 and reset to 100, 1 % of the entities respawn every
tick:

```java
public final class Decay {
    @Simulation
    void decay(Health health) { health.points--; }
}

public final class Respawn {
    private final Position position;                    // reused for every add
    private final Health health = new Health();

    @Inject
    public Respawn(World world) {
        position = world.newValue(Position.class);      // Position is an interface
    }

    @Simulation
    void respawn(@Read Health current, @EntityId long entity, Commands commands,
                 Store<Position> positions, Store<Health> healths, Store<Enemy> enemies) {
        if (current.points <= 0) {
            commands.destroy(entity);
            long fresh = commands.create();              // provisional until the end of the tick
            position.x(0);
            position.y(0);
            health.points = 100;
            positions.add(commands, fresh, position);    // copied into the buffer now
            healths.add(commands, fresh, health);
            enemies.add(commands, fresh);                // a tag
        }
    }
}
```

Random access through stores, and a flush point:

```java
public final class Chase {
    private final Position goal;

    @Inject
    public Chase(World world) {
        goal = world.newValue(Position.class);
    }

    @Simulation
    void chase(Position position, @Read Target target, @Read Store<Position> positions) {
        if (positions.has(target.entity)) {
            positions.read(target.entity, goal);
            position.x(position.x() + (goal.x() - position.x()) * 0.1f);
            position.y(position.y() + (goal.y() - position.y()) * 0.1f);
        }
    }
}

public final class Reinforcements {
    private final Position at;

    @Inject
    public Reinforcements(World world) {
        at = world.newValue(Position.class);
    }

    @Simulation
    @Flush                                // entities recorded up to here exist for the systems after this one
    void arrive(@Read Portal portal, Commands commands, Store<Position> positions) {
        at.x(portal.x());
        at.y(portal.y());
        positions.add(commands, commands.create(), at);
    }
}
```

Between ticks, through typed stores (allocation-free in steady state) or the generic calls:

```java
var positions = world.store(Position.class);     // once, at setup
var position = world.newValue(Position.class);   // once, at setup
long entity = world.create();
positions.add(entity, position);                 // immediate
positions.add(entity, position);                 // present: overwritten in place
world.add(entity, Enemy.class);                  // a tag
simulation.tick(delta);                          // a system calling `positions` in this tick would get an ISE
world.trim();                                    // after unloading a level
```

Compile note and errors:

```java
public final class Doubtful {
    @Simulation
    void a(Position p, Store<Position> positions) {}   // note: store writes to this entity mix with p's
    @Simulation
    void b(Enemy enemy) {}                             // error: Enemy is a tag; use Store<Enemy>
    @Simulation
    void c(Position p, Store<String> s) {}             // error: String is not a component
}
```

## Dependencies

- **Milestone 1**: descriptors with their value copy and defaults, `$C$$Impl` and `World.newValue`, archetype tables
  and cached transitions, entity records and handles, `World`, generated systems and contributions with `MemberInfo`,
  `SystemInfo` and `EngineContext`, groups and their defined order, `tick` with its re-entrancy and failure rules, the
  JMH harness and `ZeroAllocationTest`.

## Prerequisites from gaia and inject

**Used, present in the published jars.** Everything Milestone 1 uses, plus gaia-processing 0.2.0
`Diagnostics.Report.note` and gaia-processing-testing 0.2.0 `CompilationAssert.hadNoteContaining`.

**Missing.** None.

## Test requirements

- **Processor**: generated `$C$$Store` for an accessor component, a field component and one mixing both, for a
  component with every column kind, and for an interface tag and a class tag; generated systems with `Commands`,
  `Store<C>` and `@Read Store<C>` parameters; all compile with no warning under `-Xlint:all,-processing -Werror`. Tags
  accepted by the component step (an empty interface, a class and an abstract class without stored fields): this
  replaces Milestone 1's compile-error test for a component with no stored member. An empty `@Component` record stays
  a compile error (Milestone 1's record check, tested here with an empty record). The note:
  emitted for a writable `C` beside a writable `Store<C>`, the compilation succeeding under
  `-Xlint:all,-processing -Werror`; none with `@Read Store<C>` or `@Read C`. A compile-error test, with message and
  line, for each check of scope item 11 (`Store<C>` twice covers `@Read Store<C>` beside `Store<C>`).
- **Runtime unit tests** (`ecs`): provisional handle layout (bit 63, buffer id, sequence), uniqueness across buffers,
  rejection by `Store` and `World`; sequences continuing across flushes; a buffer whose range opens with fewer than
  2^31 sequences left (set through a package-private hook) takes a fresh id and its handles resolve; id exhaustion
  (set through the same hook) throws ISE; a stale provisional handle (kept from the previous tick, or from a discarded
  buffer) rejected with IAE; buffer growth keeps capacity; buffer reference cells null after apply and after discard;
  apply order (system order, then record order); a provisional handle created in one buffer and used in a later one;
  the resolution rule, through a package-private hook applying two buffers in reverse order: an operand created by
  the buffer applied second throws ISE at the flush, the live entity whose real handle the stale slot of an earlier
  flush holds is untouched, and the operations applied before stay applied; the rest is discarded: the failing
  buffer's later operations and the later buffers' are not applied, their reference cells are null, their provisional
  handles are stale (IAE when used next tick), the in-tick state is reset, and the next tick runs normally with reset
  apply positions (a reverse-order apply through the hook again throws ISE rather than reading a slot);
  create then destroy of the same provisional handle in one buffer; ops on an entity destroyed earlier in the flush
  are skipped; overwrite of a present component without a table move (same table, same row); present tag add (class
  and instance) is a no-op; absent remove is a no-op; value-less add gives the defaults (a class's constructor values,
  zeros for an interface); store `read`, `write` and both `add`s with values of each origin (`world.newValue`, `new`
  on a class, the user's own implementation of an interface), each reading exact values; a recorded value is copied
  at record time (a later mutation of the instance has no effect); `remove` through `Commands`; `Commands.destroy` and
  recording adds on a dead real handle throw IAE; `Store.read` throws IAE on a dead, provisional or `C`-less entity;
  `has` false for a stale handle; `read`/`write` on a tag store; `@Read` store `write` and recording throw ISE; a
  buffer retained by its host refused (ISE, nothing recorded, the world unchanged after the flush) for `create`,
  `destroy` and each store recording when used by a later system of the same group, by a system of another group and
  between ticks, its own system recording normally on the next tick, also after its run threw; every guarded `World`
  call and every world-store call throws during a tick and works after it; `write` through a writable store parameter
  retained by its host refused (ISE, the row unchanged) when used by a later system of the same group, by a system of
  another group and between ticks, while `read` and `has` work there, its own system writing normally on the next
  tick, also after its run threw; `world.add(entity, Class)` IAE for a dead, provisional or non-component argument;
  `world.store` IAE for a non-component and the same instance on every call; immediate `add`/`remove` on a
  system-parameter store throws ISE during a tick and works between ticks through the retained store; `trim` keeps
  tables and system matches and steady state afterwards; tag tables have no columns.
- **End-to-end** (`ecs-tests`): decay, respawn and chase as above with exact results; a `@Flush` system makes entities
  visible to later systems of the same tick, and without it they appear only after the tick; a system throwing after
  others recorded: their buffers are discarded, values written stay written, what a preceding `@Flush` applied stays,
  the next tick runs normally; a system recording through stores after a `@Flush` sees the earlier flush's real
  handles; a provisional handle stored in a component and used in the next tick is rejected with IAE.
- **`ZeroAllocationTest`** extended: decay and respawn over points spread on 1–100 (1 % of the entities destroyed and
  recreated per tick with two adds and a tag), a chase system reading through `@Read Store<Position>`, a `@Flush` in the
  group; between ticks, typed-store adds and removes, overwriting adds, `world.add(entity, Enemy.class)` and value-less
  adds of a data component (`store.add(entity)`, `world.add(entity, Class)`). Exactly 0 bytes after warm-up; `trim` is
  called before the warm-up, not during the measurement.

## Acceptance criteria

### Functional

- `./mvnw verify` passes, with every processor check covered by its compile-error test and the note by its test.
- The failure semantics of §4.3 hold as tested above; no structural `World` or store call succeeds during a tick.

### Performance

Harness rules and method names of Milestone 1 (vision §8.5): a single-shape benchmark has `accessor` /
`accessorBaseline` and `field` / `fieldBaseline`, its threshold applies to each shape, and `accessor` / `field` is
reported; a mixed-shape one has `library` / `shapeBaseline`; both report the ratios to `idiomaticBaseline`.

- **`CommandsBenchmark`** (mixed-shape: accessor `Position` and `Velocity`, field `Health`): `move`, `decay` and
  `respawn` over 100k entities, points spread over 1–100 (1 %) or 1–10 (10 %) and reset to the top of the range, so
  1 % or 10 % of the entities are destroyed and recreated per tick with three adds (`Position`, `Velocity`, `Health`)
  and the `Enemy` tag (`Velocity` keeps respawned entities in `move`'s tables). `shapeBaseline` runs the same loops
  (accessors over attached columns for `Position` and `Velocity`, `Health`'s field loaded and written back), then
  applies the same changes to hand-written arrays of the same layout as the engine's coalesced flush does: a
  swap-remove destroy, the final table reached through a walk of the four cached transitions (looked up once per
  flush, then reused by each identical respawn, as the flush reuses an identical run's lookups), one append into it,
  then the values copied with typed stores, column by column. `idiomaticBaseline` appends each recreated entity
  straight into its final table, with no transition. Threshold `library` / `shapeBaseline` ≥ 0.45 at 1 %, ≥ 0.35 at
  10 % ([benchmark-criteria](../decisions/benchmark-criteria.md)).
- **`StoreAccessBenchmark`** (single-shape, both shapes): 100k / 1M entities, each reading a random other entity's
  position component through `@Read Store` and writing its own position component, the same type: `Position` (accessor
  pairs) or a field class with the same `float` members, so the store copy of both shapes is measured.
  `accessorBaseline` and `fieldBaseline`: the same handle decoding, generation check and record lookup (once per read,
  as `locate` does), per-table column lookup and copy into the scratch value through its members (accessors, or fields),
  hand-written; `idiomaticBaseline`: direct row indexes into a single table's arrays. Threshold ≥ 0.90.
- **`EmptyCommandsBenchmark`** (single-shape, accessor only: like `GroupOverheadBenchmark`, it measures dispatch and
  the recording flags, not the shape): one engine with two groups of the 64 systems of `GroupOverheadBenchmark`;
  `@Param` `commands`: `with` ticks the group whose systems each also take a `Commands` and a `@Read Store<Position>`
  they do not use, with one `@Flush` in the middle; `without` ticks the group of the same systems without them. Methods
  `accessor`, `accessorBaseline` and `idiomaticBaseline`, as in `GroupOverheadBenchmark`. The ratio includes setting
  and clearing each buffer's recording flag around its system. Threshold `accessor` (`with`) / `accessor` (`without`)
  ≥ 0.95; `accessor` / `accessorBaseline` reported for both.
- **`WorldChurnBenchmark`** (extended; no hand-written equivalent, Milestone 1's exception, so neither naming applies
  and no shape is compared): between ticks, 100k entities; per operation, destroy one, create one, two adds and a tag
  add, so both methods extend Milestone 1's workload (scores do not compare with Milestone 1's report). Method
  `generic` (`world.add` plus `world.add(entity, Enemy.class)`) and method `typed` (world stores). Threshold `typed` /
  `generic` ≥ 0.95, typed never slower beyond noise: it skips one class lookup and a checked copy inside a destroy, a
  create and several row moves, a difference below the harness's resolution; the ratio is reported.

Every benchmark workload allocates exactly 0 bytes over N ticks after warm-up, counted per thread (the loop thread
and every worker) as Milestone 1's harness does ([benchmark-criteria](../decisions/benchmark-criteria.md)); JMH's
`-prof gc` is not a criterion. `CommandsBenchmark` is the benchmark with entity churn of §8.1.
`World.trim()` allocates by design and is not on the hot path: it has no throughput criterion; its test shows that
steady state is allocation-free again after it.
