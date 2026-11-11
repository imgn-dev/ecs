# Vision review, round 2

Reviewer: separate agent. Verdict: model faithful, no blockers; 9 majors, 15 minors; four round-1 resolutions
incomplete (B1, B2, M1, M10). All addressed in the revision that follows this record.

| # | Severity | Finding | Resolution |
|---|---|---|---|
| M-1 | major | Flush applies commands through per-component code | Columnar buffers, applied with type-agnostic `System.arraycopy` (§7.3) |
| M-2 | major | Observer batch semantics undefined (removed values, stale rows, filter timing) | Rounds; removals captured before moves into side buffers; adds dispatched against current state; coalescing rules (§7.8) |
| M-3 | major | Changes between ticks missed; stamping under parallelism unspecified; clamp location | Counter also advances at group-tick ends; atomic starts; per-system stores carry stamps; first-run rule; clamp at tick start (§7.7) |
| M-4 | major | Provisional handles underspecified | Bit-63 encoding with buffer id; remapping of `@EntityRef` columns; rejected by `Store`/`World` (§7.3) |
| M-5 | major | False sharing of per-worker state | Per-worker instances allocated on worker threads, padded runtime bookkeeping, scaling benchmark (§7.11) |
| M-6 | major | Shared cursors break nested iteration; `sources` by class | `newCursor()`, `RelationStore.firstSource/nextSource`, close semantics (§7.5, §7.10) |
| M-7 | major | Serialization of reference fields undefined | Allowed field types and evolution rules (§7.14) |
| M-8 | major | Failure semantics inside tick | Collected throwables, discard buffers, reset, rethrow; re-entrancy (§4.3) |
| M-9 | major | Loop shape vs package access and descriptor API | Static accessors over hoisted typed arrays (§4.1, §4.3) |
| 1–15 | minor | Override mechanics, `ChildOf` visibility, Error Prone claim, value-class fact, gaia prerequisite, retention/group key, `run` visibility, `@Changed` access, loop variants, interval clamp, `Store` gaps, templates matching/shallow copy, edge cases, consistency, missing decision records | All applied |
