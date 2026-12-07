# Milestone 11: implementation review

A separate agent reviewed the runtime (3489715), processor (b03f3ce) and end-to-end tests (6185f66) against
[the plan](../plans/milestone-11.md) and [the milestone](../milestones/milestone-11.md). It found no data race, missing
happens-before, deadlock or lost liveness in the core protocol. No blocker.

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | The opening wake happens before the tick opens: keyless roots complete inline and wake workers that see the tick closed, so the loop thread runs the first systems alone (`ParallelTick:144`, `:400`). | Fixed: completions while the tick opens count what they publish instead of waking; the opening wakes `k - 1` for all of it. `ParallelTickTest.workersWokenAtTheOpeningTakeTheNodesAKeylessRootReleases` fails without the fix. |
| 2 | major | `finish()` can self-suppress a throwable thrown twice and leave stale failure slots (`ParallelTick:461`). | Fixed: every slot cleared and the flag reset first; an identity set reports each throwable once. `aThrowableRecordedTwiceIsRethrownOnceAndLeavesNoFailureBehind`. |
| 3 | major | Per-participant `Step`/`Guard`/`FutureTask` objects written on every hand-off are not padded. | Fixed: what a step runs moved to a padded `StepCell`/`PaddedStep`; the guard's task is a `PaddedGuardTask`, padded after its `FutureTask` fields; both in the JOL check and in both source roots. |
| 4 | minor | Started workers leak when engine build fails after `Workers.start` (`EngineImpl:152`). | Fixed: `Workers.buildOrStop` wraps node creation and `parallelize`. `aBuildFailingOnceTheWorkersRunStopsThem`. |
| 5 | minor | `-Punpadded install` would install the unpadded jar under the real coordinates. | Fixed: `maven.install.skip` and `maven.deploy.skip` in the profile. |
| 6 | minor | Missing tests: chunk arrays grow only with the table count; a worker woken after tick close touches no tick state. | Fixed: `chunkArraysAndBuffersGrowOnlyWhenTheMatchingTableCountGrows`, `aWorkerWokenOutsideATickTouchesNoTickState`. |
| 7 | minor | Plan claims not held: `tick()` reads a `runner` field; `ChangeCounter.advance` branches on a plain field. | Recorded in [parallel-scheduler](../decisions/parallel-scheduler.md): one predictable branch each; the non-regression run measures them. |
| 8 | minor | `SystemNode.run` leaves `recording` set on a throw; `unparks` is a test-only atomic in production. | Fixed: `recording` cleared in a `finally`. `unparks` kept: written only beside an actual `unpark`, which costs far more (recorded in parallel-scheduler.md). |
