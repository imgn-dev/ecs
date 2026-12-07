# Benchmark acceptance criteria: a baseline per component shape, zero allocation

**Status:** accepted (Phase 1, vision). Amended by [component-shapes](component-shapes.md). `CommandsBenchmark`
thresholds decided by the owner, Milestone 3's cursor thresholds set from the measurement (below).

## Context

Every milestone needs measurable throughput and allocation criteria, comparable across the machines the benchmarks
run on. Components may have fields, accessors, or both ([component-shapes](component-shapes.md)). The field shape
(flyweights) cannot match a vectorized hand-written loop, and its gap depends on SIMD width.

## Alternatives considered

1. Absolute throughput targets: depend on hardware.
2. A single idiomatic hand-written baseline: mixes the cost of the library with the cost of the component shape, and
   varies with SIMD width.
3. **An idiomatic baseline plus one baseline per component shape** (chosen).

## Decision

- Each benchmark has hand-written baselines over the same arrays: an idiomatic SoA loop, and, per component shape it
  uses, a loop with the structure the generated code has for that shape (accessors over attached columns, or fields
  loaded and written back).
- Acceptance ratios (stated per milestone) are set against the baseline of the same shape, isolating what the library
  adds. The ratio to the idiomatic loop is reported, not gated, and so is the accessor shape against the field shape,
  separately for vectorizing and non-vectorizing hardware when they differ.
- Allocation: an exact test reads the allocated bytes of the loop thread and of every worker over N ticks after
  warm-up (with entity churn where the benchmark has it) and expects zero, in `ecs-tests` and per benchmark workload.
  JMH's `-prof gc` counts every thread, JMH's own included, so it is not a criterion. The JVM's per-thread count is
  not exact under load: it was seen to move by 896 bytes between two readings in a row on one thread, with none of
  that thread's code running between them. So the benchmark workloads' tests (`AllocationProbe`) measure a window
  again when it reads more than zero, up to three windows in a row, and keep the smallest count. An allocation on
  every tick, or recurring within one window, shows in every window and still fails the test.
- Parallel features add a scaling benchmark: speed-up per worker count.
- Results are reported at every code review with JVM, CPU and core count; forks, warm-up and measurement iterations
  are fixed in the benchmark classes. A short smoke run is part of each milestone's build check.

## Reasons

Ratios to a structurally identical baseline isolate the library's overhead across hardware; the idiomatic ratio and
the shape comparison keep the cost of each shape visible to the owner and back the guidance on shapes with numbers.
Per-thread counts are exact where the profiler mixes in threads outside the engine.

## Consequences

Each milestone document states its benchmarks and ratios.

## `CommandsBenchmark` thresholds

**Status:** decided by the owner on 2026-12-04; revisited in a later milestone.

`library` / `shapeBaseline` is gated at ≥ 0.45 at 1 % churn and ≥ 0.35 at 10 %, against a `shapeBaseline` that
mirrors the engine's coalesced flush by hand, its lookups reused across identical runs as the flush's memo reuses
them. Measured: 0.51 ± 0.02 and 0.43 ± 0.02 (0.53 and 0.41 against the earlier baseline, which looked up every
respawn's transitions and columns). Each threshold is the ratio minus 0.05, rounded down to 0.05, and is kept where
the ratio did not fall: 0.45 at 1 %, 0.35 kept at 10 %. The remaining gap has two parts:

- **The respawn system's loop.** C2 leaves the nine or so non-inlined runtime calls of the rare respawn branch in
  the row loop, which costs register spills and field reloads on every scanned row (about 1.2 ns per row at 1 %).
  Hoisting the fields into locals in the generated `run()` closes it, but breaks the `EntityIdBenchmark` and
  `EmptyCommandsBenchmark` gates.
- **Recording**, about 34 ns per respawn over the baseline: the checks, the operation-array stores, the buffer
  append and the value copy.

## Cursor thresholds of Milestone 3

**Status:** set from the fair measurement on 2026-12-06, under the owner's rule of 2026-12-04 (one honest perf pass
on a missed gate, then a threshold just under the measured ratio); revisited in a later milestone.

`QueryBenchmark` `SCAN` is gated at ≥ 0.10 and `CursorScanBenchmark` at ≥ 0.20, both shapes; the milestone stated
0.70 for both. Measured ([results](../benchmarks/milestone-3.md)): `SCAN` 0.149 ± 0.002 (accessor) and 0.208 ± 0.002
(field); `CursorScanBenchmark` 0.259 ± 0.008 and 0.298 ± 0.008. Each threshold is the lower shape's ratio minus about
0.05, rounded to 0.05. `PAIRS`, reported without a threshold, measured 0.100 and 0.101, below its 0.50 flag.

The gap has two parts, measured on `SCAN`'s accessor shape (per scanned row: library about 4.2 ns, baseline 0.6 ns):

- **The cursor loop**, about 2.3 ns per row on its own (`next()` and `entity()`, no store read). The user's
  `for (var cursor = query.cursor(); cursor.next(); )` keeps its position in the fields of a pooled cursor, which
  escapes, so C2 cannot turn it into a counted loop as it does the baseline's `for (row < n)` over locals: no
  unrolling, a range check and a field store and reload per row. Inlining `advance()` (the table switch) by a compile
  command changed the score by less than 5 %.
- **The store read**, about 1.9 ns per read on top: the null and access checks, the cursor's positioned check, the
  holder compare, the view's row store and its array loads. Every call on the read path inlines (`-XX:+PrintInlining`);
  moving the holder refresh into `read` so no call remains on it changed nothing measurable, and was not kept.

`PAIRS` costs about 10.1 ns per inner row (one cursor step and two reads, three in four of them refreshing the
store's single-entry cache), so a read costs about 3.9 ns there against 1.9 ns in `SCAN`. A per-cursor cache, the
milestone's proposed fix, would save about 1.5 ns per read and lift `PAIRS` to about 0.14, `SCAN`'s level; the cursor
loop stays the larger cost. Closing it needs an iteration the JIT can count, such as a per-table pass over row ranges
or a generated query loop: an API decision for the owner, not a tuning of this one.

The implementation review raised `PAIRS` as the milestone asks. The per-cursor cache was assessed, at about 0.14, and
not implemented: it removes the refreshes, not the cursor loop that dominates. The single-entry cache stays, and the
counted-iteration API is raised at the code gate as the real fix.

## Thresholds of Milestones 5 to 10

**Status:** set from the fair measurement on 2026-12-07, under the owner's rule of 2026-12-04 (one honest perf pass
on the missed gates, then a threshold just under the measured ratio).

The benchmarks of Milestones 5 to 10 were written and measured in one pass ([results](../benchmarks/milestone-5-10.md)).
The perf pass found one cost every engine paid: with observers in the module, each flush walked every observer's
buffer twice (`Observers.passes` and `reset`) even when no event was dispatched; a flag set when a round dispatches
now skips both. The gates below still missed after it, and are set from the measured ratio, the lower shape's minus
about 0.05:

| Benchmark (workload) | Milestone's gate | Measured (accessor / field) | Threshold |
|---|---:|---|---:|
| `ActivationBenchmark` | 0.95 | 0.89–0.92 / 1.28–1.44 | 0.84 |
| `SystemTickBenchmark` | 0.95 | 0.90–0.99 / 1.04–1.51 | 0.85 |
| `OwnTickBenchmark` (`ownTick` / `groupTick`) | 0.95 | 0.88 | 0.83 |
| `ProvidedValueBenchmark` at 1M | 0.95 | 0.91 / 1.60 | 0.86 |
| `ChangeDetectionBenchmark` `ADDED_SPARSE` | 0.90 | 1.24 ± 0.71 / 0.60 | 0.55 |
| `ChangeDetectionBenchmark` `CHANGED_QUERY` | 0.90 | 0.44 / 0.36 | 0.30 |
| `ChangeDetectionBenchmark` `STORE_WRITE_TRACKED` | 0.85 | 0.44 / 0.42 | 0.37 |
| `ChangeDetectionBenchmark` `WRITE_TRACKED_*` | 0.90 | 0.85–0.87 / 0.98–1.00 | 0.80 |
| `ChangeDetectionBenchmark` tracked / untracked writer | 0.80 | 0.23–0.24 / 0.40 | 0.18 |
| `ObserverBenchmark` `CHURN_OBSERVED` | 0.80 | 0.25 / 0.21 | 0.16 |
| `ObserverBenchmark` `CASCADE` | 0.80 | 0.24 / 0.26 | 0.19 |
| `ObserverBenchmark` `BETWEEN_TICKS` | 0.80 | 0.09 / 0.09 | 0.05 |
| `RelationshipBenchmark` `WALK_*` | 0.90 | 0.38 / 0.49 | 0.33 |
| `RelationshipBenchmark` `REPARENT` | 0.80 | 0.37 / 0.28 | 0.23 |
| `RelationshipBenchmark` `DESTROY_AND_RESPAWN` | 0.80 | 0.10 / 0.11 | 0.05 |
| `RelationshipBenchmark` `DESTROY_WITH_REMOVE` | 0.80 | 0.15 / 0.17 | 0.10 |
| `TemplateBenchmark` `SPAWN_COMMANDS` | 0.80 | 0.36 / 0.33 | 0.28 |
| `TemplateBenchmark` `SPAWN_WORLD` | 0.80 | 0.35 / 0.34 | 0.29 |
| `TemplateBenchmark` `SPAWN_OBSERVED_TRACKED` | 0.80 | 0.38 / 0.39 | 0.33 |
| `TemplateBenchmark` spawns / creates and adds | 2.0 | 1.11 / 1.06 | 1.00 |
| `OrderBenchmark` with provider edges, 10,000 systems | under 10 ms | 18.0 ms | under 20 ms |

The causes, from the code (no profile was taken within the pass):

- **Structural changes** (observers, relationships, templates): the baselines apply each operation directly to the
  tables, as the gates' wording asks. The library records it into a buffer through a store (state and access checks,
  a provisional handle), then at the flush resolves handles, finds or builds the run's target, copies through the
  descriptors, links relationships, stamps, and batches the events by round; between ticks, every `World` call is a
  round of its own with its checks and its event bookkeeping. That is the same kind of gap as Milestone 2's
  `CommandsBenchmark` (0.45 / 0.35), wider where several features stack on one operation.
- **Store calls per entity** (`STORE_WRITE_TRACKED`, `WALK_*`, `REPARENT`): each `Store.read`/`write` and each
  `RelationStore` step checks its state, looks the entity's record up and places a view, where the baselines index
  their arrays.
- **Cursor iteration** (`CHANGED_QUERY`): Milestone 3's cursor gap (0.15–0.30 of a counted loop) plus the per-row
  stamp test.
- **Tracking a written component** (tracked / untracked): the untracked writer is a plain loop C2 unrolls; the tracked
  one saves and compares each row's members and writes stamps, about four times its cost in this two-float loop. The
  generated code stays within 0.85 of the same stamping written by hand.
- **Spawns against creates and adds**: a coalesced create run already lands each entity in its final table in one
  move, as a spawn does, so a spawn saves only the per-component value copies of five adds.
- **`OrderBenchmark` with provider edges**: `Values`' checks, sorting and edge derivation (`TreeMap`s and string keys
  per use) cost about as much again as the order itself; engine build only.
- **Accessor-shape loops** (`ActivationBenchmark`, `SystemTickBenchmark`, `ProvidedValueBenchmark` at 1M): measured
  before the follow-up pass below, which restored the iteration cells; these cells are bimodal or within their noise
  of the gate, so their thresholds stay as set. Small cells (10k entities) were bimodal across forks in both the
  library and the baseline, so their ratios carry errors of the order of the ratio.

**Follow-up pass on the accessor loop** (2026-12-07). The accessor-shape iteration cells of Milestones 1 and 4
(`IterationBenchmark` at 1M and phased at 100k and 1M, `FieldKindsBenchmark` `MIXED` at 100k, `IntervalSystemBenchmark`
at 1M) had been set at 0.84–0.89. Paired runs (one fork per build, alternating) against the build before Milestone 7,
and against a direct call of the generated `run`, placed the cause: Milestone 7 moved a writer's plain loop into a
private `runPlain` per table, and C2 compiles that loop about a tenth slower than the same loop inline in `run`, the
hand-written baselines' shape. The field shape goes the other way: in a method of its own, C2 sinks the cursor's
per-row field stores out of the loop, which it does not do inline inside the group's tick, so it runs 1.3–1.4 times its
baseline. The processor now keeps the plain loop inline in `run` for systems whose components are all accessor-shaped,
and in `runPlain` when one has a field member. Measured after it, accessor / accessorBaseline over paired rounds:

| Cell | Before | After |
|---|---:|---:|
| `IterationBenchmark` at 1M | 0.88 | 1.01 |
| `IterationBenchmark` phased at 1M | 0.94 | 1.01 |
| `IterationBenchmark` phased at 100k | 0.92 | 1.00 |
| `FieldKindsBenchmark` `MIXED` at 100k | 0.93 | 1.00 |
| `IntervalSystemBenchmark` at 1M | 0.93 | 0.98 |

Field / fieldBaseline is unchanged (`IterationBenchmark` 1.35, `FieldKindsBenchmark` 2.9). These cells are back on the
milestones' gates (0.95), and their lowered thresholds are withdrawn. `ProvidedValueBenchmark` at 1M measured 0.92–1.00
after it against 0.95–1.13 before, within its noise; its threshold stays 0.86.

## Thresholds of Milestones 11 to 13, and the padding verdict

**Status:** set from the fair measurement on 2026-12-07, under the owner's rule of 2026-12-04; the padding verdict
under the owner's delegation of 2026-12-07.

The benchmarks of Milestones 11 to 13 were written and measured in one pass ([results](../benchmarks/milestone-11-13.md)).
No library change came out of the pass: the misses below are either baselines that run ahead of the library at one
participant, effects of the collector or the machine that the padded and unpadded builds share, or the accessor-loop gap
of Milestones 5 to 10, measured before the follow-up pass above restored it. Their thresholds are
set from the measured ratio minus about 0.05:

| Benchmark (gate) | Milestone's gate | Measured | Threshold |
|---|---:|---|---:|
| `ParallelLightBenchmark` field, `S_e(P) / S_b(P)` at P = 2, 4, 8 | 0.85 | 0.70, 0.83, 0.78 (accessor 1.09–1.21) | 0.65 |
| `FalseSharingParallelGcBenchmark` light, `afterFullGc`, P = 4, accessor, `r(P)` | 0.85 | 0.766 ± 0.061 (rerun, 3 forks) | 0.71 |
| Padded / unpadded library | 0.95 | 0.864 ± 0.056 and 0.890 ± 0.048 at the lowest | 0.81 |
| `SnapshotBenchmark` `readEmpty` / `readBaseline` | 0.75 | 0.69–0.74 at 10k and field 1M, 0.78–0.86 elsewhere | 0.64 |
| `SeveralEnginesBenchmark` library / baseline at two threads | 0.95 (`IterationBenchmark` at 100k) | 0.932 accessor, 0.914 field | 0.88, 0.86 |
| `EmptyCommandsBenchmark` (Milestone 2), rerun in this pass's sweep | 0.95 | 0.911 (3 forks) | 0.86 |
| `TemplateBenchmark` `SPAWN_WORLD` (Milestone 10), field, rerun in the sweep | 0.29 (set for Milestones 5 to 10) | 0.274 (3 forks) | 0.22 |

The causes:

- **`parallelLight` field speed-up:** the field-shape library runs 1.43 × its baseline at one participant, so its
  speed-up over itself looks smaller than the baseline's over its slower self; `r(P)` stays at 1.03–1.18 at every P.
  The gate compares two speed-ups and penalizes the faster start.
- **Parallel collector after a full collection:** the library's `parallelLight` at P = 4 loses 15 % after
  `System.gc()` under `-XX:+UseParallelGC` (3,439 against 4,049 ops/s as built) while its baseline does not move. The
  unpadded build loses less (3,978), so this is not false sharing between participants, and neither remedy the
  milestone names (padding the generated `$C$$Impl` instances, re-allocating per-worker state) addresses it. The
  likeliest cause is the relocation of the 1M-row columns and the worker instances by the sliding compaction.
- **Padding:** see the verdict below.
- **Snapshot loads:** the hand-written reader skips the catalogue's strings and reads into arrays it already has; the
  load matches the catalogue by name (about 130 components in the benchmark module), then fills tables, entity
  records and defaults. At 10k entities the fixed part dominates; at 1M in the field shape the per-row defaults and
  table appends do.
- **Earlier gates in the sweep:** `EmptyCommandsBenchmark` (a group of systems with empty buffers against the same
  group without buffers) measured 0.956 at Milestone 4 and 0.911 now, likely the per-system work Milestones 5 to 11
  added (the active flag, the change window, the parallel runner's check), which a group of empty buffers pays per
  system and tick; not profiled.
  `TemplateBenchmark` `SPAWN_WORLD` field moved from 0.34 to 0.27, within the noise of Milestone 10's single run.
- **Several engines:** the two engines scale exactly as their baselines (1.010 and 1.007 for 2T / 1T against the
  baselines' own), so the engines share no state; the remaining gap is the core loop's against its hand-written
  baseline, measured before the follow-up pass on the accessor loop, which brought `IterationBenchmark` at 100k and
  1M back to 1.00; not remeasured since.

Two cells stay unresolved, as `ActivationBenchmark` and `SystemTickBenchmark` did for Milestones 5 to 10: the
fork-level bimodality of 10k-entity loops on this VM (some forks run every 10k-entity loop, the hand-written baselines
included, about 35 times slower: 11,549 against 398,044 ops/s for `IterationBenchmark` accessor at 10k) makes
`SmallGroupBenchmark` (`tick(P) / tick(1)` at 10k) unreadable from three forks; it is rerun with more forks in the
results.

**Padding verdict.** Padding stays. Against the unpadded build, run in the same session class by class, the padded
library is faster beyond its error in several cells, most under the Parallel collector and after collections (for
instance `FalseSharingParallelGcBenchmark` light, P = 4, `afterYoungGcs`, accessor: 1.37 ± 0.08; independent, P = 4,
`afterFullGc`, field: 1.29 ± 0.17), and costs beyond the noise in two (0.86 and 0.89, above). Its cost is at most
272 bytes per padded object and nothing per entity.
