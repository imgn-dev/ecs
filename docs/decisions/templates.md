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
