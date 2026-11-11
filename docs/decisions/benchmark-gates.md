# Benchmark gates: accessor-structured baselines, exact allocation checks

**Status:** accepted: the baseline follows [accessor-components](accessor-components.md); the allocation gate was
decided by the owner at the Milestone 1 spike gate. Supersedes [benchmark-criteria](benchmark-criteria.md).

## Context

Every milestone needs measurable throughput and allocation criteria, comparable across machines.
[benchmark-criteria](benchmark-criteria.md) set throughput ratios against a flyweight-structured baseline and gated
allocation on JMH's `-prof gc` (`gc.alloc.rate.norm` < 0.01 B/op). The spike chose accessors, and it showed that the
JMH 1.37 GC profiler counts the bytes allocated by every thread of the JVM, JMH's own included (about 7 KB/s):
divided by the operations of a slow benchmark, that noise exceeds 0.01 B/op even for code that allocates nothing (the
idiomatic loop shows 2.5 B/op at 1M entities). The criterion cannot be met by benchmarks of under about 700,000
operations per second, which is most of them.

## Alternatives considered

1. Keep `-prof gc` and raise the threshold: a threshold loose enough for the noise hides a real allocation per tick.
2. Subtract a measured noise floor: the floor varies with the run, so the gate would be statistical.
3. **An exact per-thread count as the gate, `-prof gc` reported** (chosen).

## Decision

- **Baselines.** Each benchmark has two hand-written baselines over the same arrays: an idiomatic SoA loop, and a loop
  with the same view structure as the generated code (hand-written view classes, re-pointed per table and per row, a
  monomorphic host call): the *accessor baseline*. Acceptance ratios are set against the accessor baseline, which
  isolates what the library adds; the ratio to the idiomatic loop is reported as the cost of the component model.
- **Allocation gate.** Zero allocation is checked exactly, by reading
  `com.sun.management.ThreadMXBean.getCurrentThreadAllocatedBytes()` (and, once workers exist, the allocated bytes of
  every worker thread): `ZeroAllocationTest` in `ecs-tests` over the engine's hot path, and `BenchmarkAllocationTest`
  in `ecs-benchmarks` over the operation of every library benchmark, each expecting exactly 0 bytes after a warm-up.
  Both fail, never pass vacuously, unless the JVM supports and enables thread allocation counting. JMH's
  `gc.alloc.rate.norm` is still collected and reported, not gated.
- Parallel features add a scaling benchmark: speed-up per worker count.
- Results are reported at every code review with JVM, CPU and core count; forks, warm-up and measurement iterations
  are fixed in the benchmark classes. A short smoke run is part of each milestone's build check.

## Reasons

The exact count is deterministic and isolates the code under test from the harness. Ratios to a structurally identical
baseline isolate the library's overhead across hardware; the idiomatic ratio keeps the model's cost visible.

## Consequences

Each milestone document states its benchmarks and ratios; every library benchmark's operation must be runnable from a
plain JUnit test, outside JMH, for the allocation check.
