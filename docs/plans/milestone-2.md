# Plan: Milestone 2

Implements [Milestone 2](../milestones/milestone-2.md) (structural changes, stores and tags) on the Milestone 1 code.
The milestone document is the specification; this plan settles how, and the details the milestone leaves open. The
owner approved Milestone 1 on 2026-12-03 and asked for implementation without a plan gate.

## Order of work

Four branches off `ecs-design`, each a worktree under `.claude/worktrees/`, squashed and merged back in this order:

1. `m2-runtime` (step 1) and `m2-processor` (step 2), in parallel: they touch different modules, and the processor
   names runtime types by name only, so it builds against the API below before the runtime exists.
2. `m2-e2e` (step 3), after both: end-to-end tests and `ZeroAllocationTest`.
3. `m2-bench` (step 4), after both, in parallel with step 3: the benchmarks and their allocation tests.
4. Step 5 (records) on `ecs-design`.

`./mvnw clean verify` passes on each branch before it merges, and on `ecs-design` after each merge.

## Contract between generated code and the runtime

Steps 1 and 2 run in parallel, so they share these signatures exactly. Everything else is the owning step's choice.

```java
// be.imgn.ecs
public final class Commands { public long create(); public void destroy(long entity); }
@Retention(CLASS) @Target(METHOD) public @interface Flush {}
public abstract class Store<C> {
    protected Store(StoreSupport support, int componentId, boolean readOnly, @Nullable Commands owner);
    protected final StoreSupport support();
    protected final int componentId();
    protected final void checkAccess();       // ISE: world-owned store (owner null) while the world ticks;
                                              // also called by the three recording calls
    protected final void checkWritable();     // ISE: read-only store
    protected final void checkOwnerRunning(); // ISE: owner non-null and not recording
    protected final void checkStructural();   // ISE: the world ticks
    public abstract void read(long entity, C into);
    public abstract void write(long entity, C from);
    public abstract boolean has(long entity);
    public abstract void add(Commands commands, long entity, C value);
    public abstract void add(Commands commands, long entity);
    public abstract void remove(Commands commands, long entity);
    public abstract void add(long entity, C value);
    public abstract void add(long entity);
    public abstract void remove(long entity);
}

// be.imgn.ecs.spi
public abstract class StoreSupport {
    protected StoreSupport();
    public abstract long locate(long entity);                    // IAE: provisional, dead or stale
    public abstract Table table(int tableId);
    public abstract IllegalArgumentException missing(long entity, int componentId);  // "entity lacks C", to throw
    public abstract boolean has(long entity, int componentId);   // IAE: provisional
    public abstract Table record(Commands commands, long entity, int componentId);  // checks, appends the add;
                                                                 // the buffer's table of C, the add in its last row
    public abstract void unrecord(Commands commands);            // drops the add just recorded (its copy threw)
    public abstract void recordRemove(Commands commands, long entity, int componentId);
    public abstract Object defaults(int componentId);
    public abstract void addValue(long entity, int componentId, Object value);  // immediate, atomic
    public abstract void addDefault(long entity, int componentId);              // immediate
    public abstract void remove(long entity, int componentId);                  // immediate
    public abstract boolean ticking();
}
// ComponentDescriptor gains:
public abstract Store<?> newStore(StoreSupport support, int componentId);   // new $C$$Store(support, id, false, null)
public abstract void copyOut(Table table, int column, int row, Object into);
// EngineContext gains:
StoreSupport stores();
int storeComponentId(MemberInfo member, String binaryName);  // ISE naming the member if no descriptor
Commands commands(MemberInfo member);
// SystemInfo gains:
public SystemInfo(String host, String method, int declarationIndex, String group, boolean flush, String... components);
public boolean flush();
```

Generated `$C$$Store` bodies (a tag's `read` and `write` stop after the column check):

```java
public void read(long entity, C into) {
    requireNonNull(into, "into");
    checkAccess();
    long location = support().locate(entity);
    var table = support().table((int) (location >>> 32));
    int column = table.column(componentId());
    if (column < 0) throw support().missing(entity, componentId());
    $C$$Impl.$copyOut(table, column, (int) location, into);
}
public void write(long entity, C from) {           // as read, after:
    requireNonNull(from, "from"); checkWritable(); checkOwnerRunning(); checkAccess();
    // ... then $C$$Impl.$copyIn(from, table, column, (int) location)
}
public boolean has(long entity) { checkAccess(); return support().has(entity, componentId()); }
public void add(Commands commands, long entity, C value) {  // data component; a tag only records
    requireNonNull(commands, "commands"); requireNonNull(value, "value"); checkWritable(); checkAccess();
    var buffer = support().record(commands, entity, componentId());
    var copied = false;
    try { $C$$Impl.$copyIn(value, buffer, 0, buffer.size() - 1); copied = true; }
    finally { if (!copied) support().unrecord(commands); }
}
public void add(Commands commands, long entity) {  // data component; a tag only records
    requireNonNull(commands, "commands"); checkWritable(); checkAccess();
    var buffer = support().record(commands, entity, componentId());
    $C$$Impl.$copyIn(($C$$Impl) support().defaults(componentId()), buffer, 0, buffer.size() - 1);
}
public void remove(Commands commands, long entity) {
    requireNonNull(commands, "commands"); checkWritable(); checkAccess();
    support().recordRemove(commands, entity, componentId());
}
public void add(long entity, C value) {
    requireNonNull(value, "value"); checkWritable(); checkStructural(); support().addValue(entity, componentId(), value);
}
public void add(long entity) { checkWritable(); checkStructural(); support().addDefault(entity, componentId()); }
public void remove(long entity) { checkWritable(); checkStructural(); support().remove(entity, componentId()); }
```

The cast of the default instance is to `$C$$Impl`, which needs no unchecked conversion. `$C$$Impl` gains
`static void $copyOut(Table table, int first, int row, C into)`.

## Step 1: runtime (`ecs`)

### Public API (`be.imgn.ecs`)

- **`Commands`**, `public final class`: `create()` and `destroy(long)`, as in the milestone. It holds one field, the
  internal `CommandBuffer`, and delegates to it; `CommandBuffer` is final, so the delegation is monomorphic and
  inlined. A public constructor would put a type of a non-exported package in the API (`-Xlint:exports` fails the
  build), so the engine creates `Commands` through an access bridge: `Commands`' static initializer installs its
  private constructor and its buffer accessor into `be.imgn.ecs.internal.ApiAccess`, which forces the class's
  initialization before first use (the JDK's `SharedSecrets` pattern). A package-private `recording()` lets `Store`
  read the flag.
- **`Store<C>`**, `public abstract class`, as in the milestone's sketch: the protected constructor and the four
  protected checks are final; the checks are one field read and one compare each. `owner == null` means
  world-owned. Every parameter store has an owner, read-only ones included, so a system with any `Store` or
  `Commands` parameter gets a buffer.
- **`@Flush`**: `@Retention(CLASS) @Target(METHOD)`.
- **`World`**: `store(Class<C>)`, `add(long, Class<?>)`, `trim()`. `add(long, Object)` overwrites a present component
  and accepts tag instances. The structural calls (`create`, `destroy`, both `add`s, `remove`, `store`, `trim`) throw
  `IllegalStateException` during a tick. The Javadoc sentence "structural calls from a running system are
  unsupported" goes.

### SPI (`be.imgn.ecs.spi`)

- **`StoreSupport`**: `public abstract class` with a protected constructor documented as engine-only, implemented by
  the final `internal.StoreSupportImpl`. A final class in `spi` could not reach the world's internals. A sealed class
  permitting a class of another package fails on the class path, where both are in the unnamed module. With a single
  subclass loaded, C2's class-hierarchy analysis makes every call monomorphic. Its methods are those of the sketch,
  plus:
  - `void addValue(long entity, int componentId, Object value)`, the immediate add shared with `World.add`;
  - `boolean has(long entity, int componentId)`;
  - `boolean ticking()`.
- **`EngineContext`**: `stores()`, `storeComponentId(MemberInfo, String)` and `commands(MemberInfo)`. `commands`
  creates the member's buffer on first call and returns the same one afterwards. `storeComponentId` is the id of a
  store parameter's component; without a descriptor it fails engine build as a component parameter does, naming
  the system and the component.
- **`ComponentDescriptor`**:
  - `newStore(StoreSupport, int)`, abstract;
  - `copyOut(Table, int column, int row, Object into)`, abstract: the reverse of `copyIn`, which `StoreSupport` does
    not need but `World`-level tests and `ecs-testing` will.
- **`SystemInfo`**: the constructor with `boolean flush` and `flush()`. Milestone 1's constructor stays, with
  `flush` false.
- **`Table`**, engine-only additions:
  - `copyComponent(int componentId, int row, Table from, int fromRow)`: the component's cells, one per column,
    between two tables holding it;
  - `copyCell(int row, int column, Table from, int fromRow, int fromColumn)`: one cell, for the flush's planned
    copies;
  - `clear()`: size 0, reference cells nulled;
  - `trim()`: capacity down to `max(size, 1)`.

  Single-cell copies (`moveRow`, `swapRemove`, `copyComponent`, `copyCell`) switch on a per-column byte kind to a
  typed load and store; `System.arraycopy` through an `Object`-typed column takes the generic stub, several times
  slower for one cell, and an enum switch is measurably slower on the flush's path. Growth and `trim` use
  `Arrays.copyOf`. There is no per-component-type code. A buffer's columns for a component are a `Table`
  holding that component alone, created on the buffer's first add of it and kept.

### Internal (`be.imgn.ecs.internal`)

- **`CommandBuffer`**, final.
  - **Operation arrays:** `int[] codes` (the operation, create, destroy, add or remove, in the low two bits, the
    component of an add or a remove above them), `long[] operands` and `int[] slots` (the row in the component's
    buffer table); they grow by doubling and keep their capacity. The buffer tables are indexed by component id.
  - **Range state:** `boolean recording`, `int id`, `long nextSequence`, `long rangeStart`, `long[] resolved`, and
    `int applied` (the apply position).
  - **Ranges:** `reset()` closes the range and opens the next (scope item 2), takes a fresh id when fewer than
    2^31 sequences are left, and clears the buffer tables.
  - **Test hooks:** package-private `nextSequence(long)` and `BufferIds.next(int)`.
- **`BufferIds`**: issues and retires buffer ids (0 to 2^31 − 1); `CommandBuffer[] byId` maps a provisional
  handle's id to its buffer, with retired ids mapping to `null`. Exhaustion throws ISE.
- **`Flusher`**: applies a sequence of buffers in order (`CommandBuffer.apply()`), then resets them.
  - **Resolution:** every provisional operand goes through the rule of scope item 3 (one unsigned compare against
    its buffer's `applied`); a real operand is used as is.
  - **Dead entities:** an operation on a dead entity is skipped.
  - **Runs:** a creation plus the adds and removes recorded right after it on the same entity, or a run of adds and
    removes on one operand, applies as one creation or one move straight into the run's final table. That table is
    found by walking the cached transitions one by one, as applying the operations one by one would, so the same
    tables are created in the same order; then the added values the final table holds are copied there in record
    order, so the last add of a component gives its value. A run that ends in the entity's own table (overwrites
    only, or a run that leaves the table and comes back) applies operation by operation. A run has one operand,
    resolved once, so it throws before changing anything or not at all.
  - **Reuse:** the buffer keeps the last run it looked up (source table, operations, target table and the planned
    cell copies); a run of the same operations from the same table skips the transition walk and the column
    lookups.
  - **Throws:** a throwing operation stops the flush; the caller then discards the remaining buffers.
- **`WorldImpl`**:
  - the `ticking` flag moves here from `EngineImpl`;
  - guards on the structural calls;
  - `addValue`, shared by `World.add` and stores;
  - overwrite through a per-component scratch row (a one-row `Table`, created at first use), so a throwing getter
    leaves the entity unchanged, as Milestone 1's add does;
  - `add(long, Class)` copies the default instance;
  - `store(Class)` keeps one world-owned store per component, created on first call, returned through the one
    `@SuppressWarnings("unchecked")` helper of the milestone;
  - `trim()` trims every table;
  - a provisional handle (bit 63) is rejected with IAE by every call taking an entity.
- **`EngineImpl` / `SystemGroupImpl`**: a group holds `CommandBuffer[] buffers` and `boolean[] flush`, parallel to
  its systems.
  - **The tick loop** keeps its do-while shape. Per system: set the buffer's `recording` flag when the system has a
    buffer, run it, clear the flag, and flush everything recorded so far if the system is `@Flush`. The group's
    buffers are applied at the end of the tick.
  - **One `try`/`finally` around the loop**, not a `try` per system (which would change what C2 does with the
    loop), with a `completed` flag set after the last flush: when it is clear, the `finally` clears every flag of
    the group and discards its buffers (`discard()`, reference cells nulled); the throwable propagates. Checkstyle's
    `IllegalCatch` forbids catching `Throwable`. A throwing flush goes through the same path.

  `GroupOverheadBenchmark` and `EmptyCommandsBenchmark` check that this loop costs nothing measurable.

### Module

`module-info` declares `requires static transitive org.jspecify`: generated stores annotate their constructor's
`owner` with `@Nullable`, so modules compiling them read JSpecify through `be.imgn.ecs`.

### Unit tests

The milestone's runtime unit tests, in `ecs/src/test`, over hand-written components, descriptors and stores (a
`$Pos$$Store`-like test store per hand-written component, as Milestone 1 hand-wrote descriptors), and with
hand-written `GeneratedSystem`s for the in-tick tests.

## Step 2: processor (`ecs-processor`)

- **Component step:**
  - Tags are accepted: Milestone 1's "must store at least one member" error goes. Its test becomes the tag
    acceptance tests, plus an empty-record test that still fails as a record.
  - A tag's `$C$$Impl` has no columns, and its `$attach`, `$row`, `$load` and `$store` are empty.
- **`$C$$Impl.$copyOut(Table, int first, int row, C into)`**, static, the mirror of `$copyIn`: it writes through the
  component's own setters and fields, using `VarHandle`s and `MethodHandle`s where generated code cannot reach them.
- **`$C$$Store`**, public final, in the component's package, extending `Store<C>`:
  - a public constructor matching `Store`'s;
  - `read`, `write`, `has`, the three recording calls and the three immediate calls, as in the milestone;
  - `read` and `write` use `locate` once, then `Table.column(id)`; a negative column throws IAE naming the
    component.
  - For a tag, `read` and `write` check presence only.
- **`$C$$Component`** gains `newStore` and `copyOut`.
- **Host step:**
  - accepts `Commands`, `Store<C>` and `@Read Store<C>` (as `CommandsParameter` and `StoreParameter`), and `@Flush`;
  - the checks of scope item 11, each with its message;
  - the note for a writable `C` beside a writable `Store<C>`, through `Diagnostics.Report.note`.
  - "`Store<C>` from another compilation without `$C$$Store`" is checked by looking up `<package>.$C$$Store` in the
    elements; for the current round's components, the step already knows which stores it generates.
- **Contribution:**
  - per system with a `Commands` or `Store` parameter: `var commandsN = context.commands(info)`, then
    `new $C$$Store(context.stores(), context.storeComponentId(infoN, "C"), readOnly, commandsN)` per store
    parameter;
  - `SystemInfo` gets `flush`.
- **Generated system:** it takes the `Commands` and store instances in its constructor and passes them to the host
  call; the loop is otherwise unchanged.
- **Tests:** the milestone's processor tests, in `ecs-processor/src/test`, with the runtime types declared in the
  test sources, as Milestone 1 does.

## Step 3: end to end (`ecs-tests`)

- The milestone's end-to-end tests:
  - `Decay`, `Respawn`, `Chase` and `Reinforcements` with `Health`, `Portal`, `Enemy` and `Frozen`, all in the
    `@Simulation` group;
  - the `@Flush` visibility tests;
  - the failure-semantics tests;
  - the stale-provisional test.
- Compile-error and note tests that need the runtime.
- `ZeroAllocationTest` extended with the milestone's workloads, still counted per thread and exactly 0 bytes.

## Step 4: benchmarks (`ecs-benchmarks`)

- **New:** `CommandsBenchmark`, `StoreAccessBenchmark` and `EmptyCommandsBenchmark`; `WorldChurnBenchmark` extended
  with `generic` and `typed`. Workloads, methods, baselines and thresholds are the milestone's.
- **Each has its allocation test** in `src/test`, like Milestone 1's.
- **The report tool** learns the new benchmarks' ratios and thresholds.
- **Hand-written baselines** reuse Milestone 1's components and baseline classes where the milestone's workload
  matches; the swap-remove and transition baselines of `CommandsBenchmark` are new.
- **Full run:** the same machine and JMH settings as Milestone 1. Results go to `docs/benchmarks/milestone-2.md`,
  with Milestone 1's gates re-run to show no regression (the tick loop changed).

## Step 5: records

- `docs/benchmarks/milestone-2.md`.
- `docs/PROGRESS.md` at the code gate.
- [DECISIONS.md](../DECISIONS.md) and `typed-stores` / `deferred-commands`: the realisation notes below where they
  differ from the record.
- The milestone's API sketch amended where the code differs (`StoreSupport` abstract, the added SPI methods).

## Decisions taken by this plan

1. **`Commands` reaches its buffer through an access bridge.** It stays final, as the milestone requires, without
   exposing an internal type.
2. **`StoreSupport` is abstract, not final.** It has one implementation; calls stay monomorphic through
   class-hierarchy analysis.
3. **Every parameter store has an owner.** A system with only a `@Read Store<C>` still gets a buffer, so `owner ==
   null` alone marks a world-owned store.
4. **Buffer tables are `Table`s** holding one component, so applying an add is the same typed per-column cell copy
   as a row move.
5. **Overwrites go through a scratch row**, so `World.add` and store adds stay atomic when a getter throws, as
   Milestone 1's `World.add` is.
6. **One `try`/`finally` around the tick loop**, with a completed flag, clears the flags and discards the buffers of
   a failed tick. There is no `try` per system, which keeps the loop shape Milestone 1 tuned for C2.
7. **`ComponentDescriptor.copyOut`** is added beside `copyIn`, so runtime code can read a value without a store.

### Decisions taken during implementation

8. **`record` returns the buffer table**, the addition in its last row; there is no `buffer(...)`. A recording add
   is one support call, and the generated store copies into `buffer.size() - 1`.
9. **Recording through a world store is refused during a tick**: the three recording calls call `checkAccess()`, as
   `read`, `write` and `has` do.
10. **The flush coalesces runs** (step 1, `Flusher`): one creation or one move per entity into the final table,
    reached through the same transitions as one by one, then the values in record order; a run's lookups and copies
    are reused by the next identical run.
11. **Single-cell copies are typed**, by a switch on a per-column byte kind; growth uses `Arrays.copyOf`.
12. **`requires static transitive org.jspecify`**, for the `@Nullable` of generated stores.
13. **`CommandsBenchmark` respawns with three adds and the tag** (`Position`, `Velocity`, `Health`, `Enemy`):
    without `Velocity`, respawned entities would leave `move`'s tables. `shapeBaseline` mirrors the coalesced flush by
    hand: a swap-remove destroy, a walk of the four cached transitions (once per flush, reused by each identical
    respawn as the flush reuses an identical run's lookups), one append into the final table, then typed stores per
    column. Its thresholds are 0.45 at 1 % and 0.35 at 10 % (the owner's decision of 2026-12-04, measured 0.51 and
    0.43, [benchmark-criteria](../decisions/benchmark-criteria.md)).
14. **`EmptyCommandsBenchmark`'s systems take a `@Read Store<Position>`** beside their `Commands`.

## Exit

- `./mvnw clean verify` passes from a local repository holding no `be.imgn.ecs` artifact.
- Every test the milestone lists passes; every processor check has its compile-error test, and the note its test.
- Every allocation test reads exactly 0 bytes.
- Every benchmark meets its threshold, and Milestone 1's gates still hold.
- An implementation review by a separate agent, its blockers and majors fixed, then the code gate.
