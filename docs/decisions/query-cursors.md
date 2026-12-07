# Queries iterate with pooled cursors whose state lives in the cursor

**Status:** accepted (Phase 3, Milestone 3 plan and implementation)

## Context

Milestone 3 gives `Query` pooled and dedicated cursors, `Store.read(cursor, into)`, a frozen structure while a
cursor opened between ticks is open, and `world.commands()` applied when the last one returns. The milestone fixes the
semantics; the plan and the implementation settled where the state lives, how generated code reaches it, and what
happens on the paths the milestone leaves open.

## Alternatives considered

1. `Query` and `Cursor` as thin public views delegating to internal objects: one more hop on every `next()`.
2. **The iteration state in `Cursor` itself** (chosen): `next()`'s fast path is one increment and one compare against
   the size cached when the cursor entered its table.
3. For store reads, per-component typed array fields in each generated store: more generated code, the same loads.
4. **A `$C$$Impl` view per store**, attached to the cursor's `Columns` holder when it changes (chosen): the copy
   reuses the flyweight's member code (`$copyTo`), fields and accessors alike.

## Decision

- `Cursor` holds its table, holder, entities, row and cached size; `Query`, `Cursor`, `Cursors` and `Queries` reach
  engine state through `ApiAccess` bridges, a static field read and a monomorphic call each.
- A query's pool is an array of the configured depth (1–32) and an `int` in-use mask. `Queries.reset` after each call
  of a system method clears the mask with one store, without touching the cursors: a `Query` parameter's cursor is
  valid only within the call that obtained it, and its usability is checked when it opens or enters a table, not on
  every `next()`.
- A table's arrays live in an immutable `Columns` holder, replaced whenever an array is (growth, `trim`). A store
  caches the last holder it read through and its view; one reference compare per read detects every array change.
- `StoreSupport.frozen()` (a tick runs or a cursor opened between ticks is open) guards the immediate structural
  calls; `ticking()` alone still guards world stores.
- `world.commands()` is one world-owned buffer, created on its first call, recording while the open-cursor count is
  positive. When the count drops to zero it is applied; if applying throws, it is discarded, as a failed tick discards
  its buffers, and the throwable propagates from the `next()` or `close()` that returned the cursor, which stays
  returned.

## Reasons

The cursor loop is the hot path of between-ticks code and of queries inside systems: keeping its state in one object
avoids a delegation hop, and a one-store reset keeps a system's per-call overhead constant. The holder makes the store
cache key exact without per-table bookkeeping.

## Consequences

- A loop driven by `cursor.next()` keeps its position in a heap object, so C2 neither counts nor unrolls it:
  `QueryBenchmark` and `CursorScanBenchmark` measure 0.15–0.30 of a hand-written counted loop
  ([benchmark-criteria](benchmark-criteria.md)). Closing that gap needs an iteration the JIT can count (a per-table
  row range, or a generated query loop). On 2026-12-07 the gap was accepted: queries stay meant for cross-set and
  occasional access (vision §7.5), systems carry the bulk work, and the public `Query`/`Cursor` API stays as it is.
- A cursor a host keeps past its call is unsupported; it is caught when it reaches another table, not before.
