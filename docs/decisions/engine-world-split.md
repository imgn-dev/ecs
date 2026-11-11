# Engine and World are separate types

**Status:** accepted (confirmed by the owner at the vision gate)

## Context

The owner asked why `Engine` and `World` are distinct, and found it odd that an engine contains a world.

## Alternatives considered

1. One type that holds the data and runs the systems: hosts could only reach it through `Provider<…>`, and system
   parameters would need a narrower read-only view anyway.
2. Peers injected separately, or `Engine` renamed (`Scheduler`): the owner kept the names as they are.
3. **`World` for the data, `Engine` for running systems, `engine.world()` as accessor** (chosen).

## Decision

- `World` holds entities, tables, stores, queries, commands, templates and snapshots; it depends only on component
  descriptors and `EngineConfig`, so hosts inject it directly.
- `Engine` holds groups, handles, graphs, workers and value slots; it depends on `World` and the system
  contributions, so hosts reach it through `Provider<Engine>`.
- A system's `World` parameter gives read access only and cannot tick or toggle systems.

## Reasons

No dependency cycle between hosts and the world; systems cannot reach scheduling through the type system; data-only
uses (component tests, snapshot tools) need no scheduler.

## Consequences

Two names to learn, and `engine.world()` to reach the data from the engine.
