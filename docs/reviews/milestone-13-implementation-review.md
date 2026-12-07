# Milestone 13: implementation review

A separate agent reviewed the runtime (e84e5c3), processor (2f214db) and `ecs-testing` with the end-to-end tests
(5303a90) against [the plan](../plans/milestone-13.md) and [the milestone](../milestones/milestone-13.md). The legacy
path for hand-written contributions is deliberate until the benchmark fork merges. No blocker.

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | `withGroupType($T.class)` can name a group not accessible from the host's package: a new compile error (`ContributionGenerator:324`). | Fixed: an inaccessible group is recorded with `withGroupTypeFrom(ClassLoader)`, loaded by name; test `aGroupTheHostCannotNameIsLoadedByName`. |
| 2 | major | A component compiled before this milestone has no `layoutHash()`: engine build throws `UnsupportedOperationException`, later `AbstractMethodError` (`Composition:115`). | Fixed: engine build throws an ISE naming the component and where to recompile it; test `aComponentCompiledWithoutALayoutHashFailsNamingIt`. |
| 3 | minor | `ZeroAllocationTest`'s two engines come from class-path fixtures, not separately compiled modules; unrecorded. | Recorded in the milestone's "As built". |
| 4 | minor | `SeveralEnginesTest`'s workers likely run no node. | Fixed: a `@Parallel` `Crowd` over 4,096 rows; the test asserts each engine's workers ran chunks. |
| 5 | minor | The milestone lists "reordered" as a hash change; layout order is by type then name. | Milestone amended: a layout reorder is a member moved to a supertype. |
| 6 | minor | A built observer that was never created goes unnoticed (`EngineImpl:219`). | Fixed; test `aContributionMissingABuiltObserverFails`. |
| 7 | minor | `requireGroups` runs after creation though it needs only the built set. | Fixed: checked before creation when the built systems are known; the test asserts no host was created. |
| 8 | minor | `SystemContribution.members()` doc says systems then observers; generation uses declaration order. | Fixed. |
| 9 | minor | Tests weaker than specified: groups emptied by a condition; nothing instantiated when a component is missing; no observer in the module-path test; the two-providers message. | Added: `ConditionsTest.aRequiredGroupAConditionEmptiesFailsEngineBuild`, a construction count in `SeparateCompilationTest`, an observer in `ModulePathTest`, the two-providers message in `ConditionsTest`. |
| 10 | minor | Stray empty file `ecs-processor/src/test/java/be/imgn/ecs/processor/XX8f6tL3`. | Deleted. |
| 11 | minor | `TestEngine.hosts(A, A)` throws an undocumented IAE. | Fixed: duplicates are kept once. |
| 12 | minor | `WorkerContext.builds` skips the contract's IAE. | Fixed: it throws the contract's IAE for any member but its own system. |
