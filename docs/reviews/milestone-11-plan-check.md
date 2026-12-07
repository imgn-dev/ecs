# Milestone 11: plan check

A separate agent checked [the plan](../plans/milestone-11.md) and the revised milestone against
[the milestone](../milestones/milestone-11.md), the vision, worker-threads.md, scheduling.md and Milestones 5–10's
plans. The milestone revision contradicts nothing. Every finding is folded into the plan's "Plan check amendments".

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | blocker | Parked slots read and written with plain access: a tick could hang. | Volatile `VarHandle` access; liveness test with no spinning. |
| 2 | major | The unpadded profile's excludes hit both source roots; JOL test fails there. | Separate padded/unpadded roots; test excluded in the profile. |
| 3 | major | C taken in the VM, not on the host. | Recorded deviation: C = 10, P gated at 1, 2, 4, 8. |
| 4 | major | Per-engine and per-group scheduler state unspecified. | One engine-wide `ParallelTick`. |
| 5 | major | One-node branch in the sequential loop risks `IterationBenchmark`. | Separate runner; sequential loop unchanged. |
| 6 | major | Wake k and join-while-parked threaten `smallGroup`/`afterGap`. | Wake k − 1; leave and re-join by CAS. |
| 7–13 | minor | Cursor padding, liveness test length, limit fields, missing unit tests, chunk claiming, fixture rule, buffer allocation thread. | All folded in. |
| — | plan | Benchmarks would take over a day. | Cut to about 4–5 hours, every gated cell kept. |
