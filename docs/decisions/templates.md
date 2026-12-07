# Templates are one-row tables of their target archetype

**Status:** accepted (Phase 1, vision); per-spawn values confirmed by the owner at the vision gate. Amended by
[component-shapes](component-shapes.md).

## Context

Entity templates (prefabs) must spawn fast, during a tick too, without allocation.

## Alternatives considered

1. A list of component values applied one by one: one table transition per component.
2. **A private one-row table of the target archetype** (chosen).

## Decision

`world.template().with(value)...build()` copies values through the component's own members (references shallowly),
so any instance of the type works, into a one-row table of the target archetype, excluded from system and query
matching. `derive()` extends a template. Spawning (`world.spawn`,
`commands.spawn`) inserts a row into the cached target table with one array copy per column.

Per-spawn values: adding a component the entity already has overwrites its value in place, without a table move, so
a parameterized recipe is a plain method that spawns the template and adds the varying components through the
calling system's stores. Lambda-based entity factories are rejected: they allocate per spawn, dispatch through a
megamorphic call site per entity, and move the entity once per component set.

## Reasons

Spawning costs one row insert regardless of the component count, with no lookups.

## Consequences

Templates are immutable once built; changing one means building another. Templates are serializable like worlds.

## Implementation (Milestone 10)

- **No generated code:** templates use Milestone 1's descriptors only.
- **Builder:** one private, never-registered table per data component; `with` copies the value and checks the copied
  row (references, relationship targets), undoing a failure by removing the row; the last value wins. `build()`
  resolves the target table through the component-set map (no transition read), checks once that the row table and
  the target hold the same components (so `Table.copyRow` compares no layouts), and refuses a relationship target that
  is no longer alive.
- **State checks:** `world.template()`, `derive()` and `build()` check the observer guard, then the tick; `build()`
  then checks open cursors. `world.spawn` uses `world.create()`'s checks, then the template's world and its targets.
  `Commands.spawn` checks recording first, then `null`, then another world's template, so a refused spawn records
  nothing.
- **Buffered spawns:** `SPAWN` is operation code 1, its template in a `spawns` side array cleared by `close()` and
  `drain()`. A spawn and the adds and removes that follow it on its handle are applied together, one row insertion
  and one `copyRow`, then the run's values; a spawn with no run skips remapping and the value copy. Coalesced spawn
  runs give the same values, stamps, events and links as applying their operations one at a time, which the unit
  tests check.
- **Dead targets at a flush:** `REMOVE` goes straight into the table without the relationship (no stamp, link or event
  for it), `NONE` is stored unlinked with its events and stamps, `DESTROY_SOURCE` destroys the spawned entity and skips
  the rest of its run.
- **Copy memo:** one entry keyed on the source table and the run's operations, so interleaved recipes re-plan each
  spawn (without allocating).
