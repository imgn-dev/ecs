# Milestone 4: plan check

A separate agent checked [the plan](../plans/milestone-4.md) against [the milestone](../milestones/milestone-4.md).
No blocker; every finding is folded into the plan's "Plan check amendments".

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | `Set<PhaseDescriptor>` has no `@Default`: with no generated descriptor the set is unbound and every injector fails, so `m4-runtime` alone cannot pass; `ecs`'s module path also needs the generated factories in `provides`. | `m4-processor` merges first; `m4-runtime` merges it in and adds the `provides` entries before its final verify. |
| 2 | major | Step 2 rewords Milestone 3's kind-rule messages, which `ecs-tests`' `AspectDiagnosticsTest` asserts. | `m4-processor` updates that test. |
| 3 | minor | The milestone asks for flush points as precomputed indices; the plan kept `boolean[]` flags. | Indices. |
| 4 | minor | A phase-only cycle could be reported by both `PhaseStep` and the `processingOver` search. | The search reports only cycles containing a system. |
| 5 | minor | A cross-host cycle reported on its first system may point at a class file. | Reported on the first system of the cycle in this compilation. |
| 6 | minor | "One separately compiled test per row" undercounts the milestone's cases. | Every case listed. |
| 7 | minor | Reversing the class path changes contribution order only across roots. | Ordering hosts compiled into separate directories. |
