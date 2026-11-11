# Vision review, round 4 (after the owner's gate change)

Scope: the owner's decision (annotated `@Delta`/`@EntityId`) and the unreviewed round-3 fixes. Verdict: the decision
is applied completely and consistently; no blockers; 1 major, 9 minors, all addressed after this round.

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | Per-table latest stamp not raised when rows move, so `@Changed` systems could skip real changes | Invariant "never lower than any row stamp", raised by moves, spawns, loads, adds, writes; once per table/chunk in loops ([change-detection](../decisions/change-detection.md)) |
| 2 | minor | Bare `float` in generated-code comment | `@Delta float` |
| 3 | minor | Literal `\n` in text | Real line break |
| 4 | minor | `@EntityId`/`@Delta` placement rules | Per-entity systems and observers only; once each; never with `@Read` |
| 5 | minor | `RelationStore<C>` missing from the parameter table | Added |
| 6 | minor | Records not aligned on discard-since-last-flush; observer failure mid-flush | Records aligned; observer failure defined |
| 7 | minor | Query cursors leak on `break` in systems | Generated loop resets query pools after each call |
| 8 | minor | `world.store/query/commands/template` calls during a tick | They throw |
| 9 | minor | Layout hashes for observer classes | Observer classes carry them too |
| 10 | minor | `entity-handles` record figure; lines past 120 columns | "a few ints"; prose re-wrapped |
