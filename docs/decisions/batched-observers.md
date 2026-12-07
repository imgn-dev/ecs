# Observers are dispatched per batch, with capture-at-change for removals

**Status:** accepted (Phase 1, vision). Amended by [component-shapes](component-shapes.md).

## Context

Lifecycle observers fire for each entity that gains or loses a component, or is created or destroyed. Flushes happen
inside `tick`, so observer dispatch is on the hot path; one interface call per observer per event is per-entity
virtual dispatch. Removal observers need values the change removes, and rows move while a buffer is applied.

## Alternatives considered

1. One call per event through an `Observer` interface: per-entity megamorphic dispatch.
2. Events through gaia's `EventBus`: per-event objects and subscriber lookups.
3. Row lists recorded per event and table: stale as soon as later commands move rows.
4. **Rounds, captured removals, entity lists for adds, batched dispatch** (chosen).

## Decision

- Changes are applied in rounds (one buffer, or one `World` call between ticks), then the round's events are
  dispatched.
- Removal events (`@OnRemove`, `@OnDestroy`) capture, before the row moves, the entity, its table (for filters) and the
  values their observers read, into preallocated columnar side buffers; removal observers read those. Their component
  parameters must be `@Read`.
- Add and create events record entity handles and are dispatched after the round against current state, resolving
  rows through entity records; entities that no longer match are skipped. Add then remove of the same component in a
  round fires only the removal; remove then add fires both, removal first. Destroying an entity fires
  `@OnRemove` for each of its components, then `@OnDestroy`. Structural `World` calls from observers throw.
- Each observer has a generated class whose batch method loops over the recorded entities with `$C$$Impl` instances
  and calls the user method directly; the engine calls it once per observer per round and event. Order: host binary
  name, then declaration order.
- Observers' structural changes go through `Commands` and form further rounds of the same flush, bounded to fail fast
  on livelock; between ticks they complete before the triggering `World` call returns.

## Reasons

Same shape as systems (one virtual call per batch, a monomorphic inlinable call per entity), no allocation, and
well-defined values despite row movement.

## Consequences

The world keeps preallocated side buffers and entity lists per observed event; capturing costs a copy per removed
observed component.

## Implementation (Milestone 8)

- **Metadata:** `ObserverInfo(host, method, declarationIndex, event, observed, components...)`, with
  `withAspect`, `withChanges` and `withCaptured` copies chained in that order. Declaration indices number systems and
  observers of a host together. Generated observer classes are package-private, like system classes.
- **Dispatch:** a generated observer reads its match flags through `matches()` once per batch (a protected array
  field would break Checkstyle's `VisibilityModifier`), reads its values before `begin()`, and calls `end()` in the
  `finally` of a begun batch. `EventBatch.source(i)` gives the table whose aspect matched, so `@Nullable` presence in
  a removal batch is read from it.
- **Capture:** one side table per removal event key (`REMOVE` per component, `DESTROY`), holding the union of its
  observers' captured columns and the stamps the world tracks; `track()` reaches the side tables.
- **Rounds:** each flush buffer is a round; passes drain buffers with `CommandBuffer.drain()`, which keeps the range,
  applied and resolved records, up to 1,000 passes. Add events are deduplicated per round on the full entity handle.
  Runs holding an observed removal, creation and spawn runs included, apply one operation at a time; the others keep
  their single move.
- **Hooks:** per-table "destroy observed" and "creation observed" flags, set as tables are created, keep unobserved
  destroys and snapshot loads to one branch (Milestone 12 added the creation flag, so a load records creations only
  for tables a creation observer matches or whose relationships a policy could move).
- **Guard:** one depth counter in `WorldImpl`, reached by stores through `StoreSupport.observing()`; a between-ticks
  call that fails discards its pending events, side tables and observer buffers and resets the depth.
