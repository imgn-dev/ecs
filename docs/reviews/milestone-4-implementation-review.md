# Milestone 4: implementation review

A separate agent reviewed the implementation (runtime b5d6f39, processor 99583a4, end-to-end tests a19a60c) against
[the plan](../plans/milestone-4.md) and [the milestone](../milestones/milestone-4.md). No blocker; one major, four
minors.

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | `Schedule`: a name that is both a group key and a phase silently dropped systems: `addPhase` overwrote its entry node, and `checkSystemPhases` skipped every system whose phase is its group. A group recompiled into a phase left its systems unrun while the engine built. | Fixed: a system recording a group that has a phase descriptor, and a descriptor whose group is itself a phase, fail engine build naming the system or phase and the new group. `ScheduleTest` covers both; `EngineBuildChecksTest.aGroupRecompiledIntoAPhaseFails` covers the separately compiled case. |
| 2 | minor | `SystemChecker`: a class-file phase whose group is no longer a group annotation (or which is marked both) was reported as having no descriptor. | Fixed: its own message, "cannot place … recompile"; `PhaseErrorsTest.phaseFromAClassFileWhoseGroupIsNoLongerAGroup`. |
| 3 | minor | `Schedule`: the host-level message suggested `method = …` even when the target host has no system in the group. | Fixed: it suggests `method = …` only when the host has a system in the group, as the processor does; else it says to name a host with systems in the group. `ScheduleTest` covers both. |
| 4 | minor | `Ordering`: the compile-time cycle search rescanned every system's constraints for each node (O(S²·C)). | Fixed: successors, `@After` edges included, are computed once per search. |
| 5 | minor | `docs/decisions/processor-on-ecs.md`, cited by `ecs/pom.xml` and required by the milestone, was missing. | Written: [processor-on-ecs](../decisions/processor-on-ecs.md). |
