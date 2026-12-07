# Change detection with per-row added/changed stamps

**Status:** accepted (Phase 1, vision); counter advance extended to a system's own tick by
[unified-system-handles](unified-system-handles.md). Amended by [component-shapes](component-shapes.md).

## Context

Systems need "only entities whose Position changed (or was added) since I last ran", across groups ticked at
different rates, with changes made by other systems of the same tick, by parallel systems, and by user code between
ticks, without paying for it when nobody asks.

## Alternatives considered

1. Mark every row a writable parameter visits as changed: cheap but imprecise.
2. Dirty flags reset each tick: breaks with groups ticked at different rates.
3. A counter advanced per group tick only: a change made by a later system of the same tick is missed by earlier
   systems.
4. A counter advanced per system run only: a change made between ticks carries the start value of the last system to
   run, which that system then misses.
5. **A counter advanced at system starts, flushes and group-tick ends, with per-row stamps** (chosen), as Bevy's
   change ticks.

## Decision

- Tracked components have `changed` and `added` `int[]` columns per table (per component), moved with rows.
- The counter advances when a system starts (atomically), at every flush, and at the end of every group tick. A
  system's writes stamp its start value; other writes stamp the current value.
- A system sees rows stamped after its previous start; on its first run it sees every row as changed and added.
- A system's call stamps `changed` when a tracked member's bits differ: fields are compared at write-back; in the
  stamping loop variant, the row's tracked accessor columns are read before the call and compared after it, since
  accessor setters never stamp (one implementation class per component keeps call sites monomorphic). Stores carry
  the value they stamp: per-system (and per-worker) store instances carry the system's start value;
  `world.store(...)` stores stamp the current value. Adds stamp both.
- Wrap-around arithmetic; when 2^30 steps have passed since the last clamp, the next single-threaded check point (start
  of a `tick`, of a `world.query` pass, or of a between-ticks round) first clamps stamps and the last-start values of
  systems, queries and observers older than 2^29 steps.
- Each table keeps, per tracked component, a latest stamp never lower than any row stamp in it, so `@Changed`
  systems skip untouched tables. Row moves, spawns, snapshot loads, adds and `Store` writes raise it (`max`), the
  clamp covers it, and generated loops raise it once per table (once per chunk for `@Parallel`) from a local flag.
- `@Changed(C)`/`@Added(C)` imply `@With(C)` and count as reads of `C`.
- Tracking is enabled at engine build for components observed by systems, and later by a query that observes one
  (setup-time; it sees changes from then on). Untracked tables run the stamp-free loop variant.

## Reasons

Precise, independent of tick cadence, correct within a tick, across parallel systems and between ticks, and free for
untracked components.

## Consequences

Two `int` columns per tracked component per table, a rare clamping pass inside `tick`, and per-system store
instances. In the stamping variant, a tracked accessor component costs a read and a compare per tracked column per
row, written or not; the change-detection milestone's benchmarks measure that choice. Writes that bypass ecs (a kept
reference to a component parameter) are not seen, which is unsupported anyway.

## Implementation (Milestones 7 and later)

- **Stamp columns** are two `int[][]` in the table's `Columns` holder, indexed by component id and `null` while the
  table tracks nothing; `append` initialises a new row's stamps, and `moveRow` copies them and raises the target's
  latest stamp.
- **The counter** is a field of `StoreSupport`, advanced through `protected final int advance()`: a plain increment,
  and an atomic one once workers exist (Milestone 11, [parallel-scheduler](parallel-scheduler.md)). It advances at
  each system start, before every flush's first operation, and at the end of every tick, completed or failed; an own
  tick always flushes, so it advances like a group tick. The clamp is checked at the start of a group or own tick,
  of a `world.query` pass, before a filtered `world.query` build and before `world.commands()` is applied when the
  last cursor closes.
- **Adds:** every add path stamps where it is applied (buffered runs and creation runs, the one-at-a-time path,
  `world.add` and `Store.add`, spawns, snapshot loads), from whether the entity held the component just before. A run
  that removes and re-adds a component stamps it as a fresh add, `added` and `changed`; re-adding a present tag stamps
  nothing. A coalesced spawn run (Milestone 10) stamps every component the entity ends with as a fresh add, the same
  result as applying its operations one by one, since a flush advances the counter once. Loaded rows (Milestone 12)
  are stamped as added.
- **Writes:** `$C$$Impl` compares per member (raw bits for `float` and `double`, identity for references) through
  `$snapshot`, `$storeChanged`, `$accessorsChanged` and `$copyInChanged`; `$copyInChanged` reads every member before
  writing any cell, so a throwing getter leaves the row unchanged and unstamped. `Store.owned()` lets a generated
  `write` stamp with its owner's start or the world's counter.
- **Generated systems:** a writer runs a table whose written components are all untracked with Milestone 6's loop and
  hands any other table to `runStamping`. With accessor components only, that loop stays inline in `run`: in a method
  of its own C2 compiles it about a tenth slower. With a field member it is `runPlain`, a method of its own, where C2
  sinks the cursor's per-row field stores out of the loop, about 1.4 times faster than inline. Stamping keeps one
  touched flag per tracked written component; the `catch` exists only for written components with accessor members. A
  filtered system reads its filter stamp arrays once per table as non-null locals, and filter-only components get
  constructor ids.
- **Filtered cursors** read their stamp columns once per table; a world query's pass is tied to an open count covering
  pooled and dedicated cursors.
