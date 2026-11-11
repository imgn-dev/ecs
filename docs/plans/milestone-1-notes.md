# Milestone 1 implementation notes

Facts established while implementing the [plan](milestone-1.md), kept for the code-gate summary.

## Step 1: build scaffolding

- JMH 1.37 is the latest release (`versions:display-dependency-updates`).
- **Risk 1 resolved:** `./mvnw clean verify` after deleting `~/.m2/repository/be/imgn/ecs` passes; the reactor
  `ecs-processor` on `annotationProcessorPaths` of `ecs-tests` emits its NOTE on a `@Component` of its main sources.
- **Risk 2 resolved:** JMH's generated sources (`@State`, `@Param`, `@Setup`, `Blackhole`) compile under
  `-Xlint:all -Werror` with no exclusion; `@Param` fields may be private, so benchmark classes need no
  `VisibilityModifier` suppression.
- Two parent checks conflicted with the approved design; the owner approved targeted suppressions
  ([build-overrides](../decisions/build-overrides.md)): `VisibilityModifier` for `GeneratedSystem.java` in `ecs`,
  `ParameterNumber` for `spike` and `baseline` packages in `ecs-benchmarks`.
