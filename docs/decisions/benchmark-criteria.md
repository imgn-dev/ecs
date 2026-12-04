# Benchmark acceptance criteria: a baseline per component shape, zero allocation

**Status:** accepted (Phase 1, vision). Amended by [component-shapes](component-shapes.md). `CommandsBenchmark`
thresholds decided by the owner (below).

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
