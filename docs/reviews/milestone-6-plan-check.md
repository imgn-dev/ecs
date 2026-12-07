# Milestone 6: plan check

A separate agent checked [the plan](../plans/milestone-6.md) against [the milestone](../milestones/milestone-6.md)
and Milestones 4–5's plans. No blocker; every finding is folded into the plan's "Plan check amendments".

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | No check that a class-file value annotation has its `$V$$Value`; generated code would fail to compile. | Checked, as for phases. |
| 2 | minor | Two providers in one conditional host passed the compile check. | Error regardless of conditions. |
| 3 | minor | `Outer<T>.Inner` passed the generic check and yields a raw type. | Erasure check, enclosing types included. |
| 4 | minor | No test of `values()` listing every use. | Added. |
| 5 | minor | Engine without values: "builds" only, not "ticks". | Builds and ticks. |
| 6 | minor | `OrderBenchmark`'s variant didn't time edge derivation. | Timed. |
| 7 | minor | Messages could vary with set order. | Uses sorted. |
| 8 | minor | Array type names differ from the milestone sketch. | Sketch amended in step 5. |
