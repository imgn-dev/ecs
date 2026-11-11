# System handles are typed by their host and give its bean

**Status:** superseded by [unified-system-handles](unified-system-handles.md); was accepted (owner's decision at
the vision gate), superseding [system-handles](system-handles.md)

## Context

[system-handles](system-handles.md) let callers get one system from the engine by host class and method name, as an
untyped activation handle. The owner then asked for three more things: method names unique within a class, so the
pair always identifies one system; access to the instance a system runs on, through a handle typed by its host; and
systems outside any group ([standalone-systems](standalone-systems.md)), which need a handle that ticks them.

## Alternatives considered

1. Keep overloads and disambiguate with parameter types in the lookup: a longer, more fragile lookup for a rare need.
2. One handle type whose `group()` returns an `Optional` and whose `tick` throws for grouped systems: the type no
   longer says what the handle can do.
3. **Unique names; a sealed `SystemHandle<H>` with a grouped and a standalone subtype** (chosen).

## Decision

- The processor rejects two system methods (grouped or standalone) with the same name in one class, overloads
  included.
- `<H> SystemHandle<H> Engine.system(Class<H> host, String method)` returns the handle of that system, grouped or
  standalone; an unknown name throws when the handle is requested. Handles are requested at setup.
- `SystemHandle<H>` and `HostHandle<H>` share the sealed supertype `Activatable` (`activate()`, `deactivate()`,
  `isActive()`), which `commands.activate` and `commands.deactivate` take.
- `SystemHandle<H>` is a sealed interface offering `activate()`, `deactivate()`, `isActive()` and `H bean()`, the host
  instance inject created for the engine (the application-wide one for a `@Singleton` host).
  - `GroupedSystem<H>` adds `SystemGroup group()`; grouped systems run only through their group's tick.
  - `StandaloneSystem<H>` adds `tick(float delta)`.
  - Both subtypes are sealed, each implemented by one final class in an internal package of `be.imgn.ecs`.
- The engine indexes untyped entries; a lookup checks the requested class against the entry's host and returns a
  typed view holding `host.cast(entry.bean())`, built at setup, so no unchecked cast is needed.
- Lookups throw for an unknown or excluded system; `engine.hasSystem(host, method)` tests first.
- `<H> StandaloneSystem<H> Engine.standalone(Class<H> host, String method)` returns the standalone handle directly
  and throws for a grouped system.
- `SystemGroup.host(Class<H>)` returns a `HostHandle<H>`, scoped to one group, toggling all of that host's systems in
  that group, with the same `bean()`.
- Toggling rules are unchanged from [system-handles](system-handles.md): immediate between ticks; during any tick,
  through `commands.activate(handle)` / `commands.deactivate(handle)`, applied at the flush of the recording tick.

## Reasons

The pair (class, name) is unambiguous by construction; the handle's type says what it can do; callers reach the
host's own state (counters, settings) without injecting the host separately.

## Consequences

`bean()` returns the live host: calling its methods while a tick runs on workers is the caller's responsibility, like
any state shared with systems.
