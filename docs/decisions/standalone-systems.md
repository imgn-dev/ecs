# Standalone systems are ticked on their own

**Status:** accepted (owner's request at the vision gate); handle type superseded by
[unified-system-handles](unified-system-handles.md)

## Context

Group annotations define systems within a group. The owner also wants to define a system outside any group, run when
the user decides (a path rebuild after a level change, a debug pass), suggesting `@System` or a similar name.

## Alternatives considered

1. `@System`: imported, it shadows `java.lang.System` in the host, so every `System.nanoTime()` there breaks or needs
   qualifying.
2. A group of one, declared with a dedicated group annotation: works today but costs an annotation per system and
   blurs what a group is.
3. **`@Standalone` on the method, ticked through its handle** (chosen).

## Decision

- `@Standalone` marks a system method outside any group; it is retained in class files. Combining it with a group
  annotation is a compile error.
- Its handle is a `StandaloneSystem<H>` ([typed-system-handles](typed-system-handles.md)), whose `tick(float delta)` is
  a tick of its own with a group of one system: the system runs once (an interval system zero times or once), on the
  workers if it is `@Parallel`; its commands are applied and their observers dispatched at the end; failures follow
  the group tick's semantics. It is called from the loop thread, throws inside another tick, and does nothing while
  the system is inactive (an interval accumulator does not grow then).
- A standalone system takes no `@Before`, `@After` or `@Flush`, and ordering constraints cannot name it.
- It accepts the same parameters and kinds as grouped systems and uses the same generated system class.
- Its tick advances the change counter at its end and clamps stamps at its start, like a group tick
  ([change-detection](change-detection.md)), and applies its buffers at its end
  ([deferred-commands](deferred-commands.md)).
- `EngineConfig` filters standalone systems by host class only; `engine.systems(Standalone.class)` throws
  `IllegalArgumentException`.

## Reasons

The user can run any system at any point of the loop without inventing an annotation for it, and the tick semantics
stay those of groups.

## Consequences

The engine indexes systems by (host, name) for both kinds; a standalone tick pays the same fixed cost as a group tick
(change counter, flush) for a single system.

## Implementation (Milestone 5)

- A standalone system's `SystemInfo` has a `null` group (its `phase()` is `null` too). `withPhase`, and
  `withConstraints` with any constraint, throw `IllegalStateException` on it, and `flush = true` with a `null` group
  is `IllegalArgumentException`.
- The processor discovers `@Standalone` methods by their annotation, so a host whose only systems are standalone
  still gets a contribution; every check that treats a method as a system counts them (misplaced annotations, aspect
  annotations, parameter checks, the kind rule, unique names), and a standalone system with a group, phase,
  `@Before`/`@After` or `@Flush` annotation is a compile error.
- `engine.systems(Standalone.class)` throws `IllegalArgumentException`.
