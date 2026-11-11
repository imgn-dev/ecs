# Benchmark acceptance criteria: two baselines, zero allocation

**Status:** superseded by [benchmark-gates](benchmark-gates.md): accessor-structured baselines, and allocation gated by
exact per-thread counts (decided by the owner at the Milestone 1 spike gate)

## Context

Every milestone needs measurable throughput and allocation criteria, comparable across the machines the benchmarks
run on. The flyweight model cannot match a vectorized hand-written loop, and its gap depends on SIMD width.

## Alternatives considered

1. Absolute throughput targets: depend on hardware.
2. A single idiomatic hand-written baseline: mixes the cost of the library with the cost of the component model, and
   varies with SIMD width.
3. **Two baselines** (chosen).

## Decision

- Each benchmark has two hand-written baselines over the same arrays: an idiomatic SoA loop, and a loop with the same
  flyweight structure as the generated code.
- Acceptance ratios (stated per milestone) are set against the flyweight baseline, isolating what the library adds.
  The ratio to the idiomatic loop is reported, not gated, as the cost of plain classes.
- Allocation: `gc.alloc.rate.norm` < 0.01 B/op per tick after warm-up, measured with JMH's `-prof gc`, and an exact
  test in `ecs-tests` reading the allocated bytes of the loop thread and every worker over N ticks, expecting zero.
- Parallel features add a scaling benchmark: speed-up per worker count.
- Results are reported at every code review with JVM, CPU and core count; forks, warm-up and measurement iterations
  are fixed in the benchmark classes. A short smoke run is part of each milestone's build check.

## Reasons

Ratios to a structurally identical baseline isolate the library's overhead across hardware; the second ratio keeps
the cost of the component model visible to the owner.

## Consequences

Each milestone document states its benchmarks and ratios.
