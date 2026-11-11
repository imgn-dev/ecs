# Random access and command recording through generated typed stores

**Status:** accepted (Phase 1, vision); operations superseded by [accessor-components](accessor-components.md):
`get` returns a view instead of `read`/`write` copying into and from an instance, adds return a view on the added
values, `@Read` stores record, immediate adds belong to world-owned stores; the Decision below is the current state

## Context

Systems also need random access to components of other entities (collision, targeting), and record component adds
in command buffers, often once per entity. A generic API (`commands.add(entity, value)`, `cursor.read(type, into)`)
dispatches on the component type inside a runtime method, a call site shared by all component types: megamorphic,
per entity, and avoidable by generated code.

## Alternatives considered

1. Generic runtime methods resolving the descriptor from `value.getClass()`: megamorphic per entity.
2. Generated accessor classes users name directly (`$Position$$Access`): ugly, unstable names in user code.
3. **A runtime abstract class `Store<C>` with one generated final subclass per component** (chosen): the user call
   site's receiver is the typed store, so each call site sees one class.

## Decision

- `Store<C>` offers `get(entity)` and `get(cursor)`, which return the store's view on the row (re-pointed by every
  call), `has(entity)`, `add(commands, entity)`, which returns a view on the buffered values, `remove(commands,
  entity)`, and, on stores the world owns, the immediate `add(entity)` (returning a view on the row) and
  `remove(entity)` between ticks. Relationship components get `RelationStore<C>`, adding `add(commands, source,
  target)` and `firstSource`/`nextSource`.
- The processor generates `$C$$Store` implementing them with its own generated views and direct calls into the
  component's descriptor.
- Systems receive stores as parameters (`Store<C>` writes through its views, `@Read Store<C>` hands out read views;
  both record adds and removes, which are structural; tag stores are legal); the engine creates one instance per
  system and observer (and per worker), carrying the member's change stamp. A parameter store hands out writable views
  only during its owner's run (its read view otherwise), records only into its owner's buffer, and has no immediate
  adds or removes. Other code gets stores from `world.store(C.class)`, once; those stores throw when used during a
  tick, so every access inside systems is declared and stamped with the system's value. `world.store` returns the
  descriptor's `Store<?>` as `Store<C>` through one private helper annotated `@SuppressWarnings("unchecked")`, whose
  invariant is that the descriptor of `C` creates a `Store<C>` (approved by the owner at the Phase 2 milestones gate;
  not user-facing).
- `World`'s generic `add(entity, Class<C>)` remains for setup code between ticks; it cannot be called during a tick,
  so it is never on the hot path.

## Reasons

Monomorphic call sites at every use, no per-entity type resolution, and a readable API.

## Consequences

- Adding a component during a tick reads `positions.add(commands, entity).x(3)`, not `commands.add(entity, value)`.
- A store hands out one view at a time: code comparing two entities reads properties into locals.
