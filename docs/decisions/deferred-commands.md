# Structural changes are frozen during iteration and buffered in columnar commands

**Status:** accepted by the owner (user-placed `@Flush`, never after every system); a system's own tick applies its
buffers at its end, like a group tick ([unified-system-handles](unified-system-handles.md)). Amended by
[component-shapes](component-shapes.md).

## Context

Users must be able to create and destroy entities and add or remove components during iteration without corrupting
it, with zero allocation and deterministic results, including when systems run in parallel, and including iteration
outside `tick` (query cursors). Applying buffers happens inside `tick`, so it must not dispatch per entity.

## Alternatives considered

1. Immediate changes with iteration-safe tables (tombstones, versioned cursors): every iteration pays for the checks.
2. Apply after every system: forbids parallelism between systems.
3. Buffers of per-command objects, or values applied through per-component code: allocation, or per-entity dispatch
   at the flush.
4. **Frozen structure while iterating; columnar buffers applied at the end of the group tick, at `@Flush` barriers, or
   when the last cursor closes** (chosen), as Bevy's sync points.

## Decision

- During a tick, `World` structural calls throw; systems record into preallocated `Commands` buffers (per system and per
  chunk for `@Parallel` systems) laid out like tables: per component, one typed
  array per stored member, plus operation arrays. Values are copied in through typed stores.
- Applying an add or spawn is a row move plus one typed cell copy per column from the buffer, a switch on the
  column's kind: no per-component-type code. A creation with the adds and removes recorded right after it on the same
  entity, or a run of adds and removes on one entity, moves the entity once, straight into the table the run ends in;
  that table is found through the cached transitions one by one, so the same tables are created in the same order,
  and the values are then copied in record order. A run that ends in the entity's own table applies operation by
  operation. A run has one operand, resolved once, so it throws before changing anything or not at all.
- `commands.create()` returns a provisional handle (bit 63 set, buffer id, sequence), unique across the flush's
  buffers. At the flush, provisional handles in `@EntityRef` columns of recorded values are remapped to the real
  handles, created in buffer order. A provisional handle is accepted at the flush only in a buffer applied after the
  one that created it, or later in that same buffer; any other use throws. `Store`/`World` reject provisional
  handles.
- Buffers are applied at the end of the group tick in system order, then record order, worker buffers in chunk order.
  `@Flush` applies everything recorded so far after its system and is a barrier in the schedule.
- Between ticks, changes are immediate, except while a query cursor is open: then structural calls throw, and
  `world.commands()` buffers changes until the last open cursor closes.
- If a system throws, the buffers recorded since the last flush are discarded; what earlier flushes applied stays
  applied. If an observer throws during a flush (or between ticks), the rounds already applied stay applied and the
  rest of the flush is discarded. See [scheduling](scheduling.md).

## Reasons

Iteration stays a plain array scan; parallel systems and chunks need no locks; applying needs no dispatch; outcomes,
handles included, are deterministic. Coalescing a run skips the row moves through the tables in between (a respawn
records a creation and several adds) without changing the result.

## Consequences

A system does not see the structural changes of earlier systems of the same tick unless a `@Flush` separates them.
Component value writes (`Store.write`) are immediate, not structural. Hierarchies can be spawned in one buffer
(`childOf.parent = commands.create()`, a field: see [relationships](relationships.md)).
