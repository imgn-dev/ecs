# Milestone 11: implementation review

A separate agent reviewed the runtime (3489715), processor (b03f3ce) and end-to-end tests (6185f66) against
[the plan](../plans/milestone-11.md) and [the milestone](../milestones/milestone-11.md). It found no data race, missing
happens-before, deadlock or lost liveness in the core protocol. No blocker.

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | The opening wake happens before the tick opens: keyless roots complete inline and wake workers that see the tick closed, so the loop thread runs the first systems alone (`ParallelTick:144`, `:400`). | Pending. |
| 2 | major | `finish()` can self-suppress a throwable thrown twice and leave stale failure slots (`ParallelTick:461`). | Pending. |
| 3 | major | Per-participant `Step`/`Guard`/`FutureTask` objects written on every hand-off are not padded. | Pending. |
| 4 | minor | Started workers leak when engine build fails after `Workers.start` (`EngineImpl:152`). | Pending. |
| 5 | minor | `-Punpadded install` would install the unpadded jar under the real coordinates. | Pending. |
| 6 | minor | Missing tests: chunk arrays grow only with the table count; a worker woken after tick close touches no tick state. | Pending. |
| 7 | minor | Plan claims not held: `tick()` reads a `runner` field; `ChangeCounter.advance` branches on a plain field. | Pending: confirmed by the non-regression run, recorded in `parallel-scheduler.md`. |
| 8 | minor | `SystemNode.run` leaves `recording` set on a throw; `unparks` is a test-only atomic in production. | Pending. |
