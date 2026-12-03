# Benchmark acceptance criteria: a baseline per component shape, zero allocation

**Status:** accepted (Phase 1, vision). Amended by [component-shapes](component-shapes.md).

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
