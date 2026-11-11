# The aspect meta-annotation is @AspectAnnotation

**Status:** accepted (Phase 2, milestone drafting); renames the vision's `@Aspect`

## Context

The vision named the meta-annotation of reusable aspects `@Aspect` and the value type of
`world.query(Aspect.with(...))` `Aspect`. Both live in `be.imgn.ecs`, and two types cannot share a name in one
package.

## Alternatives considered

1. Keep `@Aspect` and rename the value type (`AspectSpec`, `Filter`): the value reads worse at every query call.
2. Move one of them to another package: splits the user-facing API for a naming problem.
3. **`@AspectAnnotation` for the meta-annotation** (chosen), in line with `@GroupingAnnotation`, `@PhaseAnnotation`
   and `@ValueAnnotation`.

## Decision

Reusable aspects are annotations marked `@AspectAnnotation(with = ..., without = ..., withAny = ...)`;
`Aspect.with(...)` builds aspect values for `world.query`.

## Reasons

Consistent naming of the meta-annotations; the shorter name stays with the type users write most.

## Consequences

The vision's examples use `@AspectAnnotation`.
