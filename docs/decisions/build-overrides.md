# Parent-setting overrides in the ecs POMs

**Status:** accepted (approved by the owner at the vision gate). Amended by [component-shapes](component-shapes.md).

## Context

The parent POM compiles with `-Xlint:all -Werror` and runs Checkstyle's `VisibilityModifier` on test sources too.
gaia's `StepProcessor` claims no annotation, so javac's `processing` lint fails modules compiled with ecs-processor and
inject-processor; component classes that test the field shape in tests and benchmarks have public mutable fields by
design.

## Alternatives considered

1. Claim the annotations in ecs-processor: impossible without diverging from gaia's `StepProcessor` and would hide
   them from inject-processor.
2. Annotate component fields to use the parent's `ignoredAnnotations` hook: clutters every test component.
3. **Targeted overrides, approved by the owner** (chosen).

## Decision

- In `ecs`, `ecs-tests`, `ecs-benchmarks` and `ecs-docs`: append `-Xlint:-processing` with `<compilerArgs
  combine.children="append">`, and the processors with `<annotationProcessorPaths combine.children="append">`, keeping
  every other parent flag, Error Prone and NullAway.
- In the same modules: a module-level Checkstyle suppressions file restating the parent's entries and adding
  `VisibilityModifier` for component source files only (by path pattern): test sources in `ecs`, main and test
  sources in the unpublished `ecs-tests` and `ecs-benchmarks` (widened by the owner at the Phase 2 milestones gate).
  It covers the component classes with public fields, which test the field shape
  ([component-shapes](component-shapes.md)).
- In `ecs-docs` (the owner approved everything on 2026-12-07, Milestone 14): the same suppressions file, with
  `VisibilityModifier` suppressed for the guide's example sources (`examples/` in the test sources), whose field
  components have public fields like the ones they document.
- In `ecs` (approved by the owner at the Milestone 1 plan gate): `VisibilityModifier` suppressed for
  `spi/GeneratedSystem.java` alone, whose `protected` fields `tables` and `tableCount` the generated `run` reads
  (the parent sets `protectedAllowed=false`).
- In `ecs-benchmarks` (same approval): `ParameterNumber` suppressed for main sources in the `spike` package, whose
  hand-written cursors take one parameter per column (`attach` of `Wide` has 16). The library baselines fetch their
  columns from the table and need no suppression.
- `ChildOf` in `ecs` uses the parent's documented hook, `checkstyle.visibility.ignoredAnnotations=be.imgn.ecs.EntityRef`
  (not an override).

## Reasons

The lint failure comes from how annotation processors claim annotations, not from the code; public mutable fields are
the plain-class shape of the owner's brief, which those components test.

## Consequences

Generated code must still compile without warnings under the parent's flags. The one suppression it may carry,
approved by the owner at the Phase 2 milestones gate, is `@SuppressWarnings("unchecked")` on a private one-line
helper giving the typed view of a reference column whose member type is parameterized (`(List<Item>[]) column`): Java
has no generic array creation, and the cast is sound because only generated code stores into that column. The
runtime has one more, on the private helper behind `world.store(Class<C>)` ([typed-stores](typed-stores.md)). Neither
is user-facing.
