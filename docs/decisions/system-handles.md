# System handles come from the engine

**Status:** superseded by [typed-system-handles](typed-system-handles.md); was accepted (owner's decision at the
vision gate), superseding the handle lookup of [system-kinds](system-kinds.md)

## Context

Systems are activated and deactivated through handles. The vision first looked them up through their group
(`update.system(Movement.class, "move")`). The owner wants to get one system directly from the engine, as a handle
only: it does not tick the system on its own.

## Alternatives considered

1. Lookup through the group only (the earlier design): the caller must know the system's group.
2. A handle that can also tick its system alone, or systems without a group: more API and scheduling cases, not
   wanted.
3. **`engine.system(host, methodName)` returning the activation handle** (chosen by the owner).

## Decision

- `SystemHandle Engine.system(Class<?> host, String method)` returns the handle of that system, whatever its group. A
  system belongs to exactly one group, so the pair identifies it; unknown or overloaded names throw when the handle
  is requested. Handles are requested at setup.
- `SystemHandle` offers `activate()`, `deactivate()`, `isActive()` and `SystemGroup group()`.
- Not to be confused with `SystemGroup Engine.systems(Class<? extends Annotation> group)`, which takes a group
  annotation and returns the group to tick.
- `SystemGroup` no longer offers per-system lookup. `SystemGroup.host(Class<?>)` remains, deliberately scoped to one
  group: it returns a `HostHandle` toggling all of that host's systems in that group.
- Toggling between ticks is immediate. While any group of the engine is ticking, a handle's `activate()`/`deactivate()`
  throw; systems toggle through `commands.activate(handle)` / `commands.deactivate(handle)`, applied at the flush of
  the tick that recorded them (its end, or an earlier `@Flush`), whatever group the target belongs to.
- Systems run only through their group's `tick`.

## Reasons

Callers toggle a system without knowing or holding its group; the scheduling model is unchanged; toggles during any
tick follow the same deferred rule as other changes.

## Consequences

Lookup is by method name (a string), checked when the handle is requested.
