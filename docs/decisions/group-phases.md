# Groups have phases; ecs ships Update and Render with pre and post phases

**Status:** accepted (owner's decision at the vision gate)

## Context

The owner wants a basic lifecycle users can follow: `update.tick(updateDelta)` runs every `@PreUpdate` system, then
every `@Update` system, then every `@PostUpdate` system, and the same for render, the delta staying a `tick` argument.

## Alternatives considered

1. Six groups, ticked one after the other by the user: six calls per frame, and nothing ties a pre group to its main
   group.
2. Shipped annotations with ordering hard-coded in the engine: users could not add phases of their own.
3. **Phases as a general mechanism, `@PhaseAnnotation`, with the shipped lifecycle declared through it** (chosen).

## Decision

- `@PhaseAnnotation(group = G.class, before = {...}, after = {...})` marks a phase annotation of group `G`; `before`
  and `after` name `G` itself (its main phase) or other phases of `G`, at least one entry in total. Phase annotations
  are retained in class files; the processor rejects phase cycles, a phase naming another group's phase, and a method
  carrying two group or phase annotations or one with `@Standalone`. Engine build checks again.
- Every system of an earlier phase runs before every system of a later one. Phases that no relation orders impose
  nothing between their systems. Each phase has an empty entry and exit node in the group's graph
  ([scheduling](scheduling.md)): entry → its systems → exit, and exit(P) → entry(Q) for each relation "P before
  Q", so empty phases keep the order transitive and the edges grow with the systems, not their pairs. A phase is not a
  flush.
- `engine.systems(G.class)` returns the group with all its phases; a phase annotation passed there throws
  `IllegalArgumentException`.
- ecs ships `@Update` with `@PreUpdate` and `@PostUpdate`, and `@Render` with `@PreRender` and `@PostRender`:
  `@Update` parallel once worker threads are configured and `@Render` declared `parallel = false`
  ([worker-threads](worker-threads.md)). Users can add their own groups, and further phases of the shipped ones.
  `EngineConfig.parallel(group, boolean)` overrides a group's declaration, since users cannot edit the shipped ones.
- The processor generates a descriptor per phase annotation (group, `before`/`after` by binary name), contributed
  with `@IntoSet`, so the engine knows every phase on the path, used or not, without reflection.

## Reasons

One `tick` per group runs the whole lifecycle; the shipped lifecycle uses the same mechanism users have, with no
special case in the engine.

## Consequences

Phase order adds constraints to the defined order ([system-ordering](system-ordering.md)); an explicit constraint
that contradicts it is a cycle.

## Implementation (Milestone 4)

- Phase descriptors are generated as `$X$$Phase extends PhaseDescriptor` (`@IntoSet`, a public `@Inject` constructor
  passing constants), the four shipped ones on `ecs`'s own compilation ([processor-on-ecs](processor-on-ecs.md)).
- `engine.systems(phase)` throws `IllegalArgumentException` naming the phase and its group.
- A phase read from a class file needs its `$X$$Phase` beside it, or the system using it is a compile error; a phase
  whose group is no longer a group annotation gets its own message. At engine build, a group key recompiled into a
  phase, and a descriptor whose group is a phase, fail naming the system or the phase.
