# Vision review, round 7

Reviewer: separate agent. Scope: the owner's decisions (delta kept as a `tick` argument, one `SystemHandle<H>` type
with its own `tick`, groups with phases and the shipped `@Update`/`@Render` lifecycle, provided values without
boxing). Verdict: decisions applied faithfully; value slots boxing-free and allocation-free; 0 blockers, 3 majors,
10 minors. All addressed in the revision that follows this record.

| # | Severity | Finding | Resolution |
|---|---|---|---|
| M1 | major | Shipped `@Update` declared parallel contradicts the opt-in recommendation | Shipped groups follow the gate-point-4 default (sequential under opt-in); `EngineConfig.parallel(group, boolean)` overrides |
| M2 | major | Engine cannot learn phase relations, or unused phases, without reflection | Generated phase descriptors contributed with `@IntoSet`; engine build merges them |
| M3 | major | No separate-compilation check for value types | Generated value descriptors; systems record compiled-against types; mismatch fails engine build |
| m1 | minor | Phase barrier nodes undefined for partial orders and empty phases | Entry and exit node per phase, exit(P) → entry(Q) per relation |
| m2 | minor | Barrier nodes absent from the sort and the scheduler | Released when ready, complete inline, counted in queue sizing |
| m3 | minor | "Phases already order the others" wrong for sibling phases | Reworded; cross-phase targets use `method`, pointed to by the error |
| m4 | minor | One-provider compile error blocks conditional alternative providers | Checked at engine build; compile error only for two unconditional providers |
| m5 | minor | Slots said to be owned by `World`, which never sees contributions | Engine owns slots; §4.2 steps added; factory receives slots |
| m6 | minor | Implicit value access might lift a provider's exclusivity | Stated that it does not |
| m7 | minor | Visibility argument wrong for providers on workers | Tick-start hand-off and tick-end barrier cited |
| m8 | minor | Missing processor checks for phases and values | Listed in §4.1 and §7.19 |
| m9 | minor | Leftover "standalone tick" wording | "A system's own tick"; statuses point to unified-system-handles |
| m10 | minor | "Per-tick data" contradicts persistence; toggling rules only in a superseded record | "Transient"; toggling restated in unified-system-handles |
