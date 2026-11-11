# Change detection with per-row added/changed stamps

**Status:** accepted (Phase 1, vision); counter advance extended to a system's own tick by
[unified-system-handles](unified-system-handles.md); write-back stamping replaced by the setters of tracked views
([accessor-components](accessor-components.md))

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
- Write-back stamps `changed` when bits differ. Stores carry the value they stamp: per-system (and per-worker) store
  instances carry the system's start value; `world.store(...)` stores stamp the current value. Adds stamp both.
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
instances. Writes that bypass ecs (a kept flyweight reference) are not seen, which is unsupported anyway.
