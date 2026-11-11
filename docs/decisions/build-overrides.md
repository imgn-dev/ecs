# Parent-setting overrides in the ecs POMs

**Status:** accepted (approved by the owner at the vision gate); the component suppression narrowed to the spike by
[accessor-components](accessor-components.md) (Milestone 1 spike gate)

## Context

The parent POM compiles with `-Xlint:all -Werror` and runs Checkstyle's `VisibilityModifier` on test sources too.
gaia's `StepProcessor` claims no annotation, so javac's `processing` lint fails modules compiled with ecs-processor and
inject-processor; the spike's flyweight component classes have public mutable fields by design.

## Alternatives considered

1. Claim the annotations in ecs-processor: impossible without diverging from gaia's `StepProcessor` and would hide
   them from inject-processor.
2. Annotate component fields to use the parent's `ignoredAnnotations` hook: clutters every test component.
3. **Targeted overrides, approved by the owner** (chosen).

## Decision

- In `ecs`, `ecs-tests` and `ecs-benchmarks`: append `-Xlint:-processing` with `<compilerArgs
  combine.children="append">`, and the processors with `<annotationProcessorPaths combine.children="append">`, keeping
  every other parent flag, Error Prone and NullAway.
- In `ecs-benchmarks`: a module-level Checkstyle suppressions file restating the parent's entries and adding
  `VisibilityModifier` for the spike's flyweight component classes only
  (`[\\/]src[\\/]main[\\/].*[\\/]spike[\\/]components[\\/][^\\/]+\.java$`), kept so the spike can be rerun. The
  owner approved this suppression for component files in `ecs`, `ecs-tests` and `ecs-benchmarks` (widened at the
  Phase 2 milestones gate) in case flyweights won; accessors won, components are interfaces without fields, and the
  other modules need no suppression ([accessor-components](accessor-components.md)).
- In `ecs` (approved by the owner at the Milestone 1 plan gate): `VisibilityModifier` suppressed for
  `spi/GeneratedSystem.java` alone, whose `protected` fields `tables` and `tableCount` the generated `run` reads
  (the parent sets `protectedAllowed=false`).
- In `ecs-benchmarks` (same approval): `ParameterNumber` suppressed for main sources in the package named `spike`,
  which hand-writes the flyweight model's static `load`/`store` helpers, one parameter per column
  (`load(Wide, 16 columns, row)` has 18). The approval also covered `baseline` packages; accessor baselines need no
  such helper, so the pattern no longer includes them.
- `ChildOf` in `ecs` uses the parent's documented hook, `checkstyle.visibility.ignoredAnnotations=be.imgn.ecs.EntityRef`
  (not an override).

## Reasons

The lint failure comes from how annotation processors claim annotations, not from the code; the spike's flyweight
fields are public by the model it measures.

## Consequences

Generated code must still compile without warnings under the parent's flags. The one suppression it may carry,
approved by the owner at the Phase 2 milestones gate, is `@SuppressWarnings("unchecked")` on a private one-line
helper giving the typed view of a reference column whose property type is parameterized (`(List<Item>[]) column`): Java
has no generic array creation, and the cast is sound because only generated code stores into that column. The
runtime has one more, on the private helper behind `world.store(Class<C>)` ([typed-stores](typed-stores.md)). Neither
is user-facing.
