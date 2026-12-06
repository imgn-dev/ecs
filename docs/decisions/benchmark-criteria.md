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
  JMH's `-prof gc` counts every thread, JMH's own included, so it is not a criterion.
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
