# System kinds, interval semantics and activation

**Status:** accepted (Phase 1, vision); handle lookup superseded by [unified-system-handles](unified-system-handles.md)

## Context

The owner requires per-entity systems, systems that touch no entity, and interval systems that run once enough delta
has accumulated, plus activation and deactivation at runtime.

## Alternatives considered

1. Separate annotations per kind (`@EachEntity`, `@Once`): redundant with the signature.
2. Interval systems that catch up with several runs per tick: spiral of death after a stall.
3. **Kind inferred from the signature, `@Interval` for intervals, handles for activation** (chosen).

## Decision

- Per-entity: at least one non-optional component parameter or a component-requiring annotation. No-entity:
  neither. Only-`@Nullable` systems are rejected.
- `@Interval(amount)`: `acc = min(acc + delta, 2 * amount)`; if `acc >= amount`, run once with `amount` as delta and
  subtract `amount`. At most one run per tick; the remainder carries over; a stall yields at most one extra run.
  Accumulators are `double`.
- `SystemHandle`s (looked up at setup by host class and method name; unknown or overloaded names throw) activate and
  deactivate systems: immediately between ticks, through `Commands` at the flush during a tick. Inactive systems are
  skipped by a boolean check and their accumulators do not grow.

## Reasons

Short declarations; predictable interval behaviour under any tick cadence; zero-cost toggling.

## Consequences

Users needing several catch-up runs per tick (fixed-step physics) tick a group several times themselves, which the
model allows.

## Implementation (Milestones 4 and 5)

- **No-entity systems** are recognized from their `SystemInfo` (no components, empty `all` and `any`) and get no
  tables. A system whose aspect has exclusions only is a compile error.
- **Interval systems** keep a `double` accumulator; the generated `run(float tickDelta)` checks it first and declares
  a local `delta` bound to the amount only when the method takes `@Delta`, so the loop or call after it is generated
  as for any system.
- **Activation** (Milestone 5) is a flag in the group runner's `boolean[]`, shared by the group tick, the system's own
  tick and the handles; an inactive system's flush point still applies. A system's own tick goes through the same
  per-system steps as a group tick (`SystemGroupImpl.tickOne`), and a failure discards only its own buffer.
