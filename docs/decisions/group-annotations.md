# Groups are user annotations marked @GroupingAnnotation

**Status:** accepted (Phase 1, vision); `parallel` default and switch in [worker-threads](worker-threads.md); retention
rule superseded by [system-ordering](system-ordering.md); shipped groups and phases in [group-phases](group-phases.md)

## Context

The loop ticks groups: `engine.systems(/* something that defines "update" */)`. Each system belongs to a group, and
the group must be named the same way where the system is declared and where the loop ticks it.

## Alternatives considered

1. A string name (`@System(group = "update")`): typos compile; strings are not refactorable.
2. A class literal attribute (`@System(group = Update.class)`): works, but noisier on every method, and `@System`
   clashes with `java.lang.System`.
3. **A user annotation that is both the marker and the key** (chosen), like inject's `@ScopingAnnotation` and gaia's
   `@SubscribingAnnotation`.

## Decision

Users declare group annotations meta-annotated `@GroupingAnnotation` (with `parallel = true` to let independent
systems of the group run concurrently). A method with such an annotation is a system of that group;
`engine.systems(Update.class)` returns the group. A method has at most one group annotation.

## Reasons

Shortest declaration (`@Update void move(...)`), type-checked, consistent with the patterns the owner already uses in
gaia and inject.

## Consequences

- `@GroupingAnnotation` itself is retained in class files, so the processor recognizes group annotations compiled in
  other modules; the user's group annotation needs no particular retention.
- The engine knows groups only through the systems that use them (no reflection on the key), so a key no system uses
  returns an empty group; `EngineConfig` can require named groups to be non-empty.
