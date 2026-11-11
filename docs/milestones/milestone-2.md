# Milestone 2: Structural changes, stores and tags

Systems change the world's structure safely during a tick through columnar `Commands` buffers, reach any entity's
components through generated typed stores, and use tags. The world's structure is frozen while a tick runs.

## Scope

1. **`Commands`** (§7.3, [deferred-commands](../decisions/deferred-commands.md)): `create` and `destroy` on the
   buffer, adds and removes through stores; preallocated columnar buffers (per component one typed array per field,
   plus operation arrays) that grow by doubling and keep their capacity; one buffer per system.
2. **Provisional handles** (§7.3): `commands.create()` returns bit 63 set, the buffer's id and a sequence number,
   unique across the buffers of a flush; usable in any buffer of the same flush; `Store` and `World` reject them.
3. **Applying** (§7.3): at the end of the group tick, buffers in system order (the defined order of Milestone 1), then
   record order; adds are a row move plus one `System.arraycopy` per field column from the buffer, with no per-type
   code; provisional handles resolved to real handles created in buffer order.
4. **`@Flush`** (§7.3, §10.3): everything recorded so far is applied right after the annotated system.
5. **Frozen structure** (§7.3): `World.create`, `destroy`, `add`, `remove`, `store` and `trim` throw
   `IllegalStateException` during a tick, as does any use of a store obtained from `world.store(...)`.
6. **Typed stores** (§4.1, §7.3, [typed-stores](../decisions/typed-stores.md)): `Store<C>` and the generated final
   `$C$$Store` (`read`, `write`, `has`, `add`/`remove` through `Commands`, and immediate `add`/`remove` between
   ticks); `Store<C>` and `@Read Store<C>` system parameters; `world.store(C.class)` between ticks.
7. **Adding a present component** (§7.3, §7.12): overwrites its value in place, without a table move; a present tag is
   a no-op. Applies to `World.add`, store adds between ticks and command adds at a flush.
8. **Tags** (§3.2, §7.13): `@Component` classes without instance fields and empty records; no columns; legal as
   `Store<Tag>`, rejected as component parameters; `world.add(entity, Tag.class)`.
9. **Failure semantics** (§4.3): a throwing system stops the tick; buffers recorded since the last flush are
   discarded; what an earlier `@Flush` applied stays applied; the in-tick state is reset; the throwable propagates.
10. **`World.trim()`** (§6 capacity): shrinks column capacities between ticks, never drops a table.
11. **Processor**: store generation, the checks below, and the warning for a writable `C` beside a writable
    `Store<C>` (§7.3 values).

## Non-goals

- Remapping provisional handles inside `@EntityRef` columns: Milestone 9. Until then a provisional handle stored in a
  component field stays provisional (documented).
- `Query`, cursors, `Store.read(cursor, into)`, `world.commands()` and freezing by open cursors: Milestone 3.
- `Commands` in no-entity systems (they arrive in Milestone 4); `@Flush` as a barrier node of the group graph:
  Milestone 4 (here it is a point in the sequential order). `@Flush` on standalone systems and
  `commands.activate`/`deactivate`: Milestone 5.
- Store change stamps: Milestone 7. Observers fired by commands: Milestone 8. `commands.spawn`: Milestone 10.
- Per-worker buffers, chunk-ordered merging, access declarations of stores for scheduling: Milestone 11.

## Modules

- **`ecs-processor`**: generates `$C$$Store` for every component; the component step accepts tags; the host step
  accepts `Commands`, `Store<C>` and `@Flush`, with the checks below.
- **`ecs`**: `Commands`, `Store<C>`, `@Flush`, buffer application, the in-tick guards, tags, `World.trim()`;
  `be.imgn.ecs.spi` gains what generated stores call to record into a buffer and to read a row through the entity
  records.
- **`ecs-tests`**: end-to-end and compile-error tests; `ZeroAllocationTest` extended.
- **`ecs-benchmarks`**: the benchmarks below.
- No POM change.

## API sketch

```java
// be.imgn.ecs
public final class Commands {
    public long create();                            // provisional handle, real after the flush
    public void destroy(long entity);                // IAE if a real handle is not alive when recorded
}

public abstract class Store<C> {                     // one generated final subclass per component
    public abstract void read(long entity, C into);  // IAE: not alive, provisional, or lacks C
    public abstract void write(long entity, C from); // immediate; ISE on a store declared @Read
    public abstract boolean has(long entity);        // false for a dead or stale handle; IAE if provisional
    public abstract void add(Commands commands, long entity, C value);   // value copied into the buffer now
    public abstract void add(Commands commands, long entity);            // a tag, or C's default values
    public abstract void remove(Commands commands, long entity);
    public abstract void add(long entity, C value);  // between ticks, immediate
    public abstract void add(long entity);
    public abstract void remove(long entity);
}

@Target(METHOD) public @interface Flush {}

public interface World {
    // Milestone 1 methods, plus:
    <C> Store<C> store(Class<C> component);          // between ticks; the instance throws if used in a tick
    void add(long entity, Class<?> component);       // a tag, or the component's default values
    void trim();                                     // between ticks
}
```

A value-less add on a data component adds the defaults the no-argument constructor gives (§3.2); on a tag store,
`read` and `write` copy nothing after the presence check, so tags follow the same rules as components with zero
fields. Operations applied at a flush skip an entity that is no longer alive (destroyed earlier in the same flush);
removing an absent component is a no-op everywhere.

**Open point for the plan's gate.** `world.store(Class<C>)` maps a `Class<C>` to a `Store<C>` held as `Store<?>`:
the one unchecked conversion in the runtime (generated code stays free of them; a generated system creates its stores
with `new $C$$Store(...)`). It needs either a single `@SuppressWarnings("unchecked")` on a private helper, whose
invariant is that the descriptor of `C` creates a `Store<C>`, or approval of another shape; the guardrails require
asking first.

**Generated:** `$C$$Store` (public final, in the component's package, extends `Store<C>`, every operation a direct
static call into `$C$$Component`), created by the engine once per system parameter (with a read-only flag for
`@Read`) and by `world.store(...)` once per component. The generated system class receives its `Commands` and stores
in its constructor and passes them straight through.

## Usage examples

All examples use the `@Simulation` group and the components of Milestone 1.

Tags:

```java
@Component
public final class Enemy {}           // no instance fields: a tag

@Component
public record Frozen() {}             // an empty record is a tag too
```

Structural changes during a tick, with a provisional handle used again in the same buffer:

```java
public final class Respawn {
    private final Position position = new Position();   // reused for every add

    @Simulation
    void respawn(@Read Health health, @EntityId long entity, Commands commands,
                 Store<Position> positions, Store<Enemy> enemies) {
        if (health.points <= 0) {
            commands.destroy(entity);
            long fresh = commands.create();              // provisional until the end of the tick
            position.x = 0;
            position.y = 0;
            positions.add(commands, fresh, position);    // copied into the buffer now
            enemies.add(commands, fresh);                // a tag
        }
    }
}
```

Random access through stores, and a flush point:

```java
public final class Chase {
    private final Position goal = new Position();

    @Simulation
    void chase(Position position, @Read Target target, @Read Store<Position> positions) {
        if (positions.has(target.entity)) {
            positions.read(target.entity, goal);
            position.x += (goal.x - position.x) * 0.1f;
            position.y += (goal.y - position.y) * 0.1f;
        }
    }
}

public final class Waves {
    @Simulation
    @Flush                                // entities recorded up to here exist for the systems after this one
    void spawnWave(@Read Portal portal, Commands commands, Store<Position> positions) { ... }
}
```

Between ticks, through typed stores (allocation-free in steady state) or the generic calls:

```java
var positions = world.store(Position.class);     // once, at setup
long entity = world.create();
positions.add(entity, position);                 // immediate
positions.add(entity, position);                 // present: overwritten in place
world.add(entity, Enemy.class);                  // a tag
simulation.tick(delta);                          // a system calling `positions` in this tick would get an ISE
world.trim();                                    // after unloading a level
```

Compile warning and errors:

```java
public final class Doubtful {
    @Simulation
    void a(Position p, Store<Position> positions) {}   // warning: write-back overwrites store writes to this entity
    @Simulation
    void b(Enemy enemy) {}                             // error: Enemy is a tag; use Store<Enemy>
    @Simulation
    void c(Position p, Store<String> s) {}             // error: String is not a component
}
```

## Dependencies

- **Milestone 1**: descriptors with static `load`/`store` and defaults, archetype tables and cached transitions, entity
  records and handles, `World`, generated systems and contributions, groups and their defined order, `tick` with its
  re-entrancy and failure rules, the JMH harness and `ZeroAllocationTest`.

## Prerequisites from gaia and inject

**Used, present in the published jars.** Everything Milestone 1 uses, plus gaia-processing 0.1.2
`Diagnostics.Report.warning` and gaia-processing-testing 0.1.2 `CompilationAssert.hadWarningContaining`.

**Missing.** None.

## Test requirements

- **Processor**: generated `$C$$Store` for a data component, for a component with every column kind and for a tag;
  generated systems with `Commands`, `Store<C>` and `@Read Store<C>` parameters; all compile with no warning under
  `-Xlint:all,-processing -Werror`. A test for the warning (writable `C` and writable `Store<C>`; none with
  `@Read Store<C>` or `@Read C`). A compile-error test, with message and line, for each check: a tag as a component
  parameter; a record with components (kept from Milestone 1, message updated); `Store` raw, with a wildcard or a
  non-component argument; `Store<C>` twice for one `C`; `Commands` twice; `@Read` on `Commands`; `@Flush` on a method
  that is not a system; a system whose only parameters are `Commands` or stores (no component parameter, until
  Milestone 4).
- **Runtime unit tests** (`ecs`): provisional handle layout, uniqueness across buffers, rejection by `Store` and
  `World`; buffer growth keeps capacity; apply order (system order, then record order); a provisional handle created
  in one buffer and used in a later one; ops on an entity destroyed earlier in the flush are skipped; overwrite of a
  present component without a table move (same table, same row); present tag add is a no-op; absent remove is a
  no-op; value-less add gives the defaults; `@Read` store `write` throws; every guarded `World` call and every
  world-store call throws during a tick and works after it; `trim` keeps tables and system matches and steady state
  afterwards; tag tables have no columns.
- **End-to-end** (`ecs-tests`): respawn and chase as above with exact results; a `@Flush` system makes entities
  visible to later systems of the same tick, and without it they appear only after the tick; a system throwing after
  others recorded: their buffers are discarded, values written stay written, what a preceding `@Flush` applied stays,
  the next tick runs normally; a system recording through stores after a `@Flush` sees the earlier flush's real
  handles.
- **`ZeroAllocationTest`** extended: a respawn system recording 1 % destroys and creates with two adds and a tag per
  tick, a chase system reading through `@Read Store<Position>`, a `@Flush` in the group; between ticks, typed-store
  adds and removes, overwriting adds and `world.add(entity, Enemy.class)`. Exactly 0 bytes after warm-up; `trim` is
  called before the warm-up, not during the measurement.

## Acceptance criteria

### Functional

- `./mvnw verify` passes, with every processor check covered by its compile-error test and the warning by its test.
- The open point above is settled at the plan's gate before implementation.
- The failure semantics of §4.3 hold as tested above; no structural `World` call succeeds during a tick.

### Performance

Harness rules of Milestone 1. Ratios are `library` / `flyweightBaseline`; `library` / `idiomaticBaseline` reported.

- **`CommandsBenchmark`**: `move` plus a respawn system over 100k entities; per tick, 1 % or 10 % of the entities are
  destroyed and recreated with two adds and a tag. Baseline: the same flyweight loops, then the same changes applied
  directly to hand-written arrays of the same layout (entity records, swap-remove, column append). Threshold ≥ 0.80
  at 1 %, ≥ 0.60 at 10 %.
- **`StoreAccessBenchmark`**: 100k / 1M entities, each reading a random other entity's `Position` through
  `@Read Store<Position>` and writing its own component. Baseline: the same handle decoding, generation check, record
  lookup and flyweight load, hand-written; idiomatic: direct row indexes. Threshold ≥ 0.90.
- **`EmptyCommandsBenchmark`**: the 64 systems of `GroupOverheadBenchmark`, each also taking a `Commands` and a
  `Store<Position>` it does not use, with one `@Flush` in the middle. Threshold ≥ 0.95 of Milestone 1's group.
- **`WorldChurnBenchmark`** (extended): between ticks, 100k entities; per operation, destroy one, create one, two
  typed-store adds and a tag add. Throughput reported, with its ratio to Milestone 1's generic path.

All benchmarks: `gc.alloc.rate.norm` < 0.01 B/op. `CommandsBenchmark` is the benchmark with entity churn of §8.1.
`World.trim()` allocates by design and is not on the hot path: it has no throughput criterion; its test shows that
steady state is allocation-free again after it.
