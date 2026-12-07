# Module structure

**Status:** accepted (Phase 1, vision)

## Context

The brief asks for `ecs-parent`, `ecs` and `ecs-processor`, welcomes `ecs-testing`, and asks for JMH benchmarks.
End-to-end tests need user code compiled through both ecs-processor and inject-processor against the real runtime.

## Alternatives considered

1. End-to-end tests inside `ecs-processor`: its tests would need the runtime, which is compiled with the processor,
   creating a build cycle.
2. Benchmarks in `ecs` test sources: JMH needs its own annotation processing and a runnable jar.
3. **Separate unpublished `ecs-tests` and `ecs-benchmarks` modules** (chosen).

## Decision

`ecs-parent` (aggregator, inherits `be.imgn.parent:parent`); `ecs-processor` (processor path only, depends on
gaia-processing, not on `ecs`); `ecs` (runtime, module `be.imgn.ecs`, exported `be.imgn.ecs.spi` for generated code,
compiled with ecs-processor and inject-processor); `ecs-testing` (user test helpers); `ecs-tests`,
`ecs-benchmarks` and `ecs-docs`, the user guide (not published). Reactor order: ecs-processor, ecs, ecs-testing,
ecs-tests, ecs-benchmarks, ecs-docs.

## Reasons

Mirrors gaia and inject (runtime / processor / testing), keeps the processor off user class paths, keeps tests and
benchmarks out of published artifacts, and avoids a dependency cycle between the processor and the runtime.

## Consequences

Using a reactor module on `annotationProcessorPaths` must work (verified in Milestone 1; fallback: a hand-written
`ChildOf` descriptor checked against a generated one).

## Implementation

The reactor resolves `ecs-processor` on `ecs`'s own `annotationProcessorPaths` (Milestone 4,
[processor-on-ecs](processor-on-ecs.md)), so the hand-written `ChildOf` fallback is not needed. A user module that
exports a package holding hosts or components needs `requires transitive be.imgn.ecs`, since its generated public
classes use `ecs` and inject types.

`ecs-testing` (Milestone 13) holds `TestEngine` and the AssertJ entry points `EcsAssertions`, `WorldAssert` and
`EntityAssert`; it is a named module exporting `be.imgn.ecs.testing` with `requires transitive be.imgn.ecs`, and is
published with the other libraries. `ecs-docs` (Milestone 14) holds the user guide, its generator and its compiled
examples; like `ecs-tests` and `ecs-benchmarks`, it is never installed or deployed and is excluded from central
publishing.
