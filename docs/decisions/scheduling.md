# Defined order, parallelism derived from declared access

**Status:** ordering accepted by the owner (no numeric priorities), its targets superseded by
[system-ordering](system-ordering.md); the graph accepted (owner's request); the parallelism switch decided by the owner
in [worker-threads](worker-threads.md); phase barriers and provider edges in [group-phases](group-phases.md) and
[provided-values](provided-values.md)

## Context

Within a group, systems run in a defined order. Independent systems should run in parallel, derived from the access
each system declares, and parallel execution must not change results, hang on failures, or lose its speed-up to
false sharing.

## Alternatives considered

1. Numeric priorities: brittle across modules.
2. Order derived from data dependencies only: no user control, surprising.
3. Parallelism between systems without any user action: state shared through injected services is invisible to the
   engine, so it would silently race.
4. **Explicit `@Before`/`@After`, deterministic defaults, a graph per group, run in parallel once the user provides
   worker threads** (chosen).

## Decision

The owner confirmed at the vision gate: no numeric priorities; ordering stays as below, with targets refined by
[system-ordering](system-ordering.md). The owner asked for a graph of the systems to find what can run in parallel.

- Order (refined by [system-ordering](system-ordering.md)): a topological sort of the constraint edges that, among
  the systems ready next, picks the lowest (host binary name, declaration index); declaration order and class names
  are only this tie-break.
- Access: component and `Store` parameters (writes unless `@Read`); aspect, `@Changed`, `@Added` and `Query`
  components (reads); declared resources (`@Reads`/`@Writes` with any class as key); no-entity systems exclusive
  unless they declare access; systems of one host always conflict; `@Flush` is a barrier.
- Every group is a graph of its systems, built at engine build: an edge per ordering constraint
  ([system-ordering](system-ordering.md)) and one from each system to every later conflicting system, transitively
  reduced; acyclic since all edges follow the defined order; a `@Flush` system is a barrier node. Systems without a
  path between them may run at the same time.
- With worker threads ([worker-threads](worker-threads.md)), groups not declared `parallel = false` run the graph on the
  workers (predecessor counts reset per
  tick from a preallocated array, a preallocated ready queue; inactive or non-firing systems complete at once); others
  run the defined order, a topological order of the graph, on the loop thread.
- `@Parallel` splits one system's rows across workers, in any group, with one generated system instance per worker;
  the processor rejects writable `Store` parameters, and `@Read Store` parameters of components the system writes, on
  such systems.
- Workers are platform threads from the user's `ThreadFactory`, stopped at `@PreDestroy`/`Engine.close()`; each
  allocates its own per-worker state on its own thread; runtime-owned per-worker bookkeeping is padded to 128 bytes;
  hand-off through a preallocated reusable barrier on volatile/atomic state with spin-then-park; the loop thread
  participates.
- Failures: workers catch throwables into preallocated slots and still arrive at the barrier; the tick stops starting
  systems, discards the command buffers recorded since the last flush (and, for an observer failing mid-flush, the
  rest of that flush), resets its state and rethrows the first throwable on the loop thread.
  Re-entrant `tick` throws.

## Reasons

Users control order where it matters; the default is stable and safe; parallel results equal the sequential order
under the stated contract (mutable state shared only through components and declared resources).

## Consequences

- Hosts of `@Parallel` methods must be thread-safe for those methods.
- A copying GC may later colocate per-worker objects; the scaling benchmark detects it, and the milestone delivering
  parallelism chooses a remedy if needed.
- Worker coordination costs microseconds per tick; tiny groups may be faster sequentially, which benchmarks report.

## Implementation (Milestones 4, 6 and 11)

- **The order is computed once, at engine build**, by the internal `Schedule`: Kahn's algorithm over constraint,
  phase and provider edges, releasing every ready keyless node (phase entry and exit) before any system, then the
  ready system with the lowest (host binary name, declaration index). Every engine-build check of Milestone 4 runs
  there, including a group key recompiled into a phase (a system recording group `G` while a descriptor makes `G` a
  phase) and a descriptor whose group is itself a phase. Cycle messages name every node in order, with `" -> "`
  between nodes and `" -(provides v.V)-> "` on a provider edge (Milestone 6); the processor's compile-time messages
  use the same arrows.
- **No graph at tick time in a sequential group:** the group keeps a flat `GeneratedSystem[]` in the defined order,
  an `int[]` of flush positions and a `boolean[]` of active flags (Milestone 5). A group whose systems have no buffer
  runs a plain loop and one flush over an empty range at its end, so the counter still advances and observers still
  run.
- **Provider edges** (Milestone 6) join a provider to each consumer of the same group, across its phases; standalone
  systems get none.
- **Parallel groups** (Milestone 11) keep the graph, reduced transitively, with its keyless nodes:
  [parallel-scheduler](parallel-scheduler.md).
