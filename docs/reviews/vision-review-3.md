# Vision review, round 3

Reviewer: separate agent. Verdict: no blockers; 1 major, 15 minors; all earlier resolutions present (two completed
here). All findings addressed after this round; no fourth review has run (the owner decides at the gate).

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | Generation ≥ 2^31 sets bit 63, so real handles could look provisional; wrap-around | 31-bit generations, indices retired instead of wrapping ([entity-handles](../decisions/entity-handles.md)) |
| 2 | minor | Stores/queries from `World` used inside systems escape scheduling and stamping | They throw during a tick (§7.5) |
| 3 | minor | Query cursors in `@Parallel` systems; nested cursors for parameters | Per-worker queries, preallocated cursor pool (§7.5) |
| 4 | minor | No guarantee for loop code between ticks | Allocation-free between ticks too; typed stores advised (§8.1) |
| 5 | minor | Failure wording vs `@Flush` | Only buffers since the last flush are discarded (§4.3) |
| 6 | minor | Interval example arithmetic | Corrected (§3.2) |
| 7 | minor | Query example reads components the aspect does not require; missing-component read | `@With` added; `Store.read` throws, `has` checks (§7.5) |
| 8 | minor | `run` signature vs own match arrays; id assignment wording; `trim` | `run(float)` over own tables; ids at `World` build; `trim` never drops tables |
| 9 | minor | Reference write barriers, empty tables, `@Changed` scans, overstated claim | Compare references before storing; skip empty tables; per-table latest stamp; reworded (§4.3, §6) |
| 10 | minor | Allocation criterion loose | < 0.01 B/op plus an exact zero-allocation test (§8.1) |
| 11 | minor | `NONE` policy with recycled indices | Lists always unlinked; generation check (§7.10) |
| 12 | minor | Observer gaps | Destroy fires `@OnRemove` then `@OnDestroy`; `World` calls throw; no `float`; always active; pre-build changes; no tick hooks (§7.8) |
| 13 | minor | Layout drift across separately compiled modules | Layout hashes checked at engine build (§7.18) |
| 14 | minor | Lint on generated code | Generated code warning-free under the parent's flags, tested (§10.5) |
| 15 | minor | Visibility bullet wording and mechanism | Renamed as an override; module suppressions file by path pattern, `ecs` tests included (§10.5) |
| 16 | minor | Several engines per process | One injector per engine (§7.18) |
