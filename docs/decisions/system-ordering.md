# Ordering constraints name a host or one precise system

**Status:** accepted (owner's request at the vision gate); supersedes the ordering targets of
[scheduling](scheduling.md); extended by [group-phases](group-phases.md) and [provided-values](provided-values.md)

## Context

`@Before`/`@After` named host classes, constraining all of a host's systems in the group. The owner wants to order a
system relative to one precise system, as in `@Before(Foo.class, "bar")`. Java annotations take no positional pairs:
only an element named `value` can be given without its name, so that exact syntax cannot compile.

## Alternatives considered

1. A string such as `@Before("com.example.Foo#bar")`: no compile-time link to the class, breaks on renames.
2. `@Before(Foo.class)` only, splitting hosts to order finer: forces the class structure to follow the schedule.
3. **`value` (the class) plus an optional `method` element: `@Before(value = Foo.class, method = "bar")`** (chosen).

## Decision

- `@Before` and `@After` take `Class<?> value` and `String method` (default empty: all of the host's systems in the
  same group and phase, see [group-phases](group-phases.md); a system in another phase is named with `method`). Both are
  repeatable, one target each.
- `value` defaults to `void.class`, which means the declaring class: `@Before(method = "foo")` orders a system against
  another system of its own class, overriding declaration order (refined by the owner at the same gate). The
  processor rejects an annotation with neither a class nor a method, a host-level constraint on the declaring class
  itself, and a system naming itself.
- A constraint relates systems of the same group. The processor reads the target class (from sources or class files)
  and rejects a `method` that names no system of it, a system of another group or a standalone system, and a
  host-level constraint whose class has no system in the group and phase. Engine build checks again.
- A target absent at engine build (its host excluded by a condition or a filter, or its module absent) leaves the
  constraint without effect.
- No numeric priorities (the owner's earlier confirmation stands).
- The defined order is per system: a topological sort of the constraint edges that, among the systems ready next,
  picks the lowest (host binary name, declaration index). Declaration order and class names are only this tie-break,
  so systems of different classes interleave when constraints say so. Cycles are errors, as in
  [scheduling](scheduling.md).
- Group and aspect annotations must survive compilation so the processor can read a target's group from its class
  file: the processor rejects `@Retention(SOURCE)` on them (the default, `CLASS`, suffices).
- Generated code records targets by binary name, not class literal, so a target whose module is absent from the path
  is also without effect.

## Reasons

The constraint stays type-checked on the class, the method name matches the engine lookup
(`engine.system(Foo.class, "bar")`), which unique names make unambiguous, and excluding a feature module does not
break the systems around it.

## Consequences

Each constraint is an edge of the group's graph ([scheduling](scheduling.md)), so it also holds when the group runs
in parallel, even between systems that do not conflict.

## Implementation (Milestones 4 and 5)

- Contributions record constraints through `SystemInfo.withConstraints(OrderingConstraint...)`, every `@Before`
  first then every `@After`, each in the order written; a host-level constraint has `method` `""`, and a same-class
  constraint names the declaring class. Metadata is added by `with...` copies (`withPhase`, `withInterval`,
  `withConstraints`) rather than constructor parameters.
- Compile-time cycle detection runs once all rounds are over, over every system and phase of the compilation and the
  class-file hosts its constraints name, transitively; a cycle is reported once, on its first system in the
  compilation. A cycle made only of class-file systems is left to engine build.
- Standalone systems (Milestone 5) are never ordering targets: a precise target that is standalone fails, naming both
  systems, and a host-level target counts the host's grouped systems only.
