# One handle type per system, with an optional group and its own tick

**Status:** accepted (owner's decision at the vision gate); supersedes [typed-system-handles](typed-system-handles.md)

## Context

[typed-system-handles](typed-system-handles.md) split handles into `GroupedSystem<H>` (with `group()`) and
`StandaloneSystem<H>` (with `tick`), because a grouped system was not to be ticked on its own. The owner asked why:
`group()` can be optional and `tick` available on every system.

## Alternatives considered

1. Keep the sealed split: the type says whether a system can be ticked alone, at the cost of two types and a second
   lookup method.
2. **One `SystemHandle<H>` with `Optional<SystemGroup> group()` and `tick(float delta)`** (chosen by the owner).

## Decision

- System method names are unique per class (unchanged); `<H> SystemHandle<H> Engine.system(Class<H> host, String
  method)` returns the handle of any system; `Engine.standalone` is dropped. Lookups throw for an unknown or excluded
  system; `engine.hasSystem(host, method)` tests first.
- `SystemHandle<H>` offers `activate()`, `deactivate()`, `isActive()`, `H bean()`, `Optional<SystemGroup> group()`
  (empty for a standalone system) and `tick(float delta)`. It is a sealed interface with one final implementation in
  an internal package; a lookup returns a typed view holding `host.cast(entry.bean())`, built at setup.
- `tick(delta)` is the system's own tick, a tick with a group of one: it runs the system once (an interval system zero
  times or once), applies its commands and dispatches their observers, with the group tick's failure semantics. A
  grouped system ticked this way runs outside its group's tick, where its phase and ordering constraints have nothing
  to order; an interval system keeps one accumulator for all its ticks. It is called from the loop thread, throws
  inside another tick, and does nothing while the system is inactive.
- `SystemGroup.host(Class<H>)` returns a `HostHandle<H>` with `bean()`; `SystemHandle` and `HostHandle` share the
  sealed supertype `Activatable`, taken by `commands.activate`/`commands.deactivate`.
- Toggling is immediate between ticks. While any tick runs, `activate()`/`deactivate()` throw; systems toggle
  through `commands.activate(handle)`/`commands.deactivate(handle)`, applied at the flush of the recording tick (its
  end or an earlier `@Flush`), whatever group the target belongs to, if any.

## Reasons

One type and one lookup; any system can be run on demand (a debug step, a test) without declaring it standalone.

## Consequences

Running a grouped system on its own is the caller's responsibility: the constraints that order it within its group
do not apply there.

## Implementation (Milestone 5)

- **Generated systems carry their host:** `GeneratedSystem(SystemInfo, Object host)`, so `bean()` needs no lookup.
- **Views:** a system handle is equal by its entry, a host handle by (group, host binary name). Each entry holds its
  `Optional<SystemGroup>` preallocated, so `group()` allocates nothing; the milestone's allocation rule outweighs the
  convention of `Optional` as a return type only.
- **Handles of another engine** are recognized by their world, after the null and recording checks.
- **Lookups:** `engine.system` with a class that is not the generated host fails as an unknown system
  (`IllegalArgumentException`). A bean that is not an instance of the class (another class loader) fails with
  `IllegalArgumentException`, never `ClassCastException`.
- **`SystemGroup.host(Class)`** makes `SystemGroup` no longer a functional interface.
- **Recorded activation:** `Commands.activate`/`deactivate` record operations in the buffer's arrays with codes below
  `ADD` (since Milestone 10: `CREATE 0, SPAWN 1, DESTROY 2, ACTIVATE 3, DEACTIVATE 4, ADD 5, REMOVE 6` on 3 bits),
  their targets in a `switches` side array cleared with the buffer. An activation operation is a run of its own and
  never joins a structural run.
