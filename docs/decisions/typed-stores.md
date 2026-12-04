# Random access and command recording through generated typed stores

**Status:** accepted (Phase 1, vision). Amended by [component-shapes](component-shapes.md).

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

- `Store<C>` offers `read(entity, into)`, `write(entity, from)`, `has(entity)`, `read(cursor, into)`,
  `add(commands, entity, value)`, `add(commands, entity)` for tags and default values, `remove(commands, entity)`,
  and between ticks
  `add(entity, value)`, `add(entity)` and `remove(entity)`. Relationship components get `RelationStore<C>`, adding
  `firstSource`/`nextSource`. Values are copied through the component's own members, so `into`, `from` and `value`
  may be any instance of `C`: a `world.newValue(C.class)` value, a `new C()`, or the user's own implementation.
- The processor generates `$C$$Store` implementing them with static calls into the component's `$C$$Impl` (the
  value copies `$copyIn` and `$copyOut`) and calls on the world's `StoreSupport`, an abstract class of
  `be.imgn.ecs.spi` with the engine's class as its single implementation, so its calls stay monomorphic. A recorded
  add is one `StoreSupport.record` call, which returns the buffer's table of the component, the add in its last row,
  where the store copies the value.
- Systems receive stores as parameters (`Store<C>` writes, `@Read Store<C>` reads; tag stores are legal); the engine
  creates one instance per system and observer (and per worker, read-only), carrying the member's change stamp; a
  parameter store writes only during its owner's run and throws `IllegalStateException` otherwise; between ticks its
  `read`, `has` and the immediate `add`/`remove` stay allowed (adds stamp the current counter). Other code gets them
  from `world.store(C.class)`, once; those stores throw when used during a tick, recording through `Commands`
  included, so every access inside systems is declared and stamped with the system's value. `world.store` returns
  the descriptor's `Store<?>` as `Store<C>` through one private helper annotated `@SuppressWarnings("unchecked")`,
  whose invariant is that the descriptor of `C` creates a `Store<C>` (approved by the owner at the Phase 2 milestones gate; not user-facing).
- `World`'s generic methods (`world.add(entity, value)`) remain for setup code between ticks; they cannot be called
  during a tick, so they are never on the hot path. They resolve the component type through a `ClassValue` that maps
  each runtime class to its nearest `@Component` supertype once; a class that is two components at once is rejected
  with `IllegalArgumentException`.

## Reasons

Monomorphic call sites at every use, no per-entity type resolution, and a readable API.

## Consequences

- Adding a component during a tick reads `positions.add(commands, entity, value)`, not `commands.add(entity, value)`.
- Writing the current entity's component through a store while it is also a writable parameter is overwritten by the
  parameter's write-back if the component has fields, and mixes with the parameter's accessor writes otherwise;
  documented, and the processor emits a note about that combination.
- The value copy reads the source through the component's members; those call sites stay monomorphic while one class
  reaches them, as with `world.newValue` values, which share the hot path's `$C$$Impl`.
