# Vision review, round 1

Reviewer: separate agent. Verdict: model fidelity good; 2 blockers, 12 majors, 14 minors. All addressed in the
revision that follows this record.

| # | Severity | Finding | Resolution |
|---|---|---|---|
| B1 | blocker | Observers dispatched by one interface call per event (per-entity virtual dispatch) | Batched observers, one call per observer per batch ([batched-observers](../decisions/batched-observers.md)) |
| B2 | blocker | Query cursor reads, `Lookup`, `Commands.add` dispatch through a shared descriptor call site per entity | Generated typed `Store<C>` subclasses as receivers ([typed-stores](../decisions/typed-stores.md)) |
| M1 | major | Change counter per group tick misses same-tick changes; int wrap; no `added` stamps; later queries | Per-run counter, clamp pass, separate added/changed columns, lazy tracking for later queries |
| M2 | major | Flyweight claims unsound (no scalar replacement, no vectorization); 1.25× likely unreachable | Unconditional write-back when untracked; trade-off stated; two baselines, gate on the flyweight baseline |
| M3 | major | Relying on JIT trusting final instance fields | Loop variants chosen once per table |
| M4 | major | Parallel systems race on injected services | Opt-in per group, stated contract, `@Reads`/`@Writes` resources |
| M5 | major | `@Parallel` with writable random access races | Processor rejects writable `Store`, and `@Read Store` of written components, on `@Parallel` |
| M6 | major | Out-of-tick iteration unprotected | Open cursors freeze structure; `world.commands()` applied on last close |
| M7 | major | Writes to relation targets bypass reverse index | `@EntityRef` of `@Relation` never written back; re-targeting is structural |
| M8 | major | Empty-multibinding prerequisite wrong (inject supports `@Provides @Default` sets) | Prerequisite dropped; `@Default` empty sets, verified in Milestone 1 |
| M9 | major | Workers never stopped; `@Provides` gets no `@PreDestroy` | Engine is an `@Inject @Singleton` with `@PreDestroy`; daemon workers |
| M10 | major | Parent override `-Xlint:-processing` not raised | Raised at the gate (§10.5) with checkstyle/Error Prone needs |
| M11 | major | `ChildOf` needs ecs-processor in the runtime build | Build order and fallback stated in §5 |
| M12 | major | Code generation undescribed for most artifact kinds | §4.1 lists each generated artifact and variant |
| m1–m14 | minor | Names, bit compare, allocation figure, World provenance, interception scope, handle hoisting, provisional handles, intrusive reverse index, interval clamp, observer/toggle semantics, `transient`, hand-off visibility, incomplete decision records, smaller gaps | All applied |
