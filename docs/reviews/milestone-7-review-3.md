# Milestone 7 review, round 3

Reviewer: separate agent. Verdict: the round-2 audit resolutions touching this milestone hold in the text: #2 (the
clamp forward note to Milestone 8's `attach`/`clampStart` on `GeneratedObserver` and its between-ticks round check,
matching Milestone 8, the vision §7.7 *Wrap-around* and the change-detection record), #3 (Milestone 1's `Table`
forward note names `changedStamps`, `addedStamps`, `latestStamp`, `raiseLatestStamp` exactly as sketched here), #5
(the declaration block: `HealthBar`, `Body` as data, `Prey` as a tag, `Hunter`) and #7 (`Hunter.prey` a plain `long`,
matching Milestone 9's comment); the provisional-handle resolution rule changes nothing here (a flush still advances
the counter before its first operation, and what a throwing flush applied keeps its stamps, as Milestone 2's failure
semantics imply); one small gap remains on where the clamp check sits in the tick check order; 0 blockers, 0 majors,
1 minor.

| # | Severity | Location | Finding | Suggested fix | Resolution |
|---|---|---|---|---|---|
| 1 | minor | Scope *Wrap-around and clamp* ("at the start of a tick (of a group or of one system)"); Test requirements, clamp bullet; M5 check order as extended by M8 and M11 (delta, closed, tick running, observer, open cursor) | The clamp check's place relative to the tick checks is not stated. The vision and the change-detection record require a single-threaded check point, which holds only once every check has passed: a re-entrant `tick` from inside a running system (on a worker in Milestone 11) or from an observer is rejected by the tick-running or observer check, and a clamp run before that check would rewrite stamps and last starts while systems hold `since`/`start` in locals and other workers stamp concurrently. | State that the check runs after all of Milestone 5's checks (as extended by Milestones 8 and 11) pass and before the first system runs (in Milestone 11, on the loop thread before workers are released). Add to the clamp unit test: with the counter past the threshold, a tick rejected by a check (from inside a running system, with a cursor open) does not clamp, and the next accepted tick does. | Clamp placed after every tick check and before the first system; test added |
