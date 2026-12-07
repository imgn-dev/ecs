# Milestone 8: implementation review

A separate agent reviewed the runtime (d0192bc), processor (4796d3f) and end-to-end tests (d9829c4), in the current
code that Milestones 9–12 extended, against [the plan](../plans/milestone-8.md) and
[the milestone](../milestones/milestone-8.md). No blocker.

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | A generated observer read and null-checked its values after `begin()` and before its `try`: an unprovided non-`@Nullable` value threw without `end()`, the counter stayed at the batch's start, and a change stamped right after was missed by the next batch (`ObserverGenerator.open`). | Fixed: values are read before `begin()`. `ObserverGenerationTest.valuesAreReadAndCheckedBeforeTheBatchStarts`; `ObserverFailuresTest.anObserverFailingItsValueCheckLeavesNoStartOpen` failed before the fix. Systems have no `end()` (the tick's end advances the counter, failed or not), so their generator needs no change. |
| 2 | minor | No end-to-end test of a round failing in the middle of a buffer. | `ObserverCommandsTest.aRoundFailingInTheMiddleOfABufferKeepsItsEarlierOperationsAndDispatchesNothingOfIt`: the operation before the throw stays applied, the later buffer never applies, the failed pass's add is never dispatched. |
| 3 | minor | Handle passing between observers tested between ticks only. | `ObserverCommandsTest.aHandleCreatedByALaterObserverAndUsedByAnEarlierOneFailsTheTickDuringATick`, then a normal tick. |
| 4 | minor | No test of a tick rejected from an observer past the clamp threshold. | `ObserversTest.aTickRejectedFromAnObserverPastTheClampThresholdLeavesStampsAndTheNextAcceptedTickClamps`. |
| 5 | minor | No test that a coalesced run with unobserved removals stays one move while observers exist. | Not testable through behaviour: a coalesced run looks up the same transitions, creates the same tables and leaves the same rows, stamps and events as one applied operation by operation (forcing the one-at-a-time path left every observable unchanged). The single move is a cost, gated by the `CommandsBenchmark` and `ObserverBenchmark` `churnUnobserved` runs. |
| 6 | open issue | An anonymous class implementing a `@Component` interface made a processor generate an `Outer$1` reference that did not compile (seen once in `ecs-tests` during the Milestone 7 fixes). | Not reproducible on the current code, in a processor test or in `ecs-tests`. `LocalComponentStep` now skips class trees without annotations before `Trees.getElement`, which may attribute a local or anonymous class early; `LocalComponentTest.anonymousImplementationOfAComponentBesideAHost` guards it. |
