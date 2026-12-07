# Parallelism is switched on by a user-provided ThreadFactory

**Status:** accepted (owner's decision at the vision gate)

## Context

Parallel execution needs the user to accept a contract: systems share mutable state only through components and
declared resources, since state in injected services is invisible to the engine. The vision first proposed opting in
per group; the owner suggested switching parallelism on when the user provides the threads.

## Alternatives considered

1. Opt-in per group (`@GroupingAnnotation(parallel = true)`): shipped groups need a configuration override anyway.
2. A user-provided `Executor`: submitting work each tick allocates in common implementations (`ForkJoinPool` wraps
   each task; `ThreadPoolExecutor` on a `LinkedBlockingQueue` allocates a node), and tasks queued behind other work
   delay the tick; zero allocation would depend on the executor passed in.
3. **A user-provided `ThreadFactory`** (chosen by the owner): the engine keeps long-lived workers it controls.

## Decision

- `EngineConfig.workers(ThreadFactory)` (worker count `availableProcessors() - 1`, the loop thread taking part) or
  `EngineConfig.workers(ThreadFactory, int)` switches parallelism on; providing it accepts the contract. Without it,
  the engine creates no thread: every group and every `@Parallel` system runs on the loop thread.
- With workers, every group runs its graph in parallel unless declared `@GroupingAnnotation(parallel = false)`
  (`parallel` defaults to `true`); the shipped `@Render` is declared `parallel = false`, the shipped `@Update` is not.
  `EngineConfig.parallel(group, boolean)` overrides a declaration.
- Workers are created at engine build by the factory, must be platform threads (engine build rejects a virtual
  thread), and are stopped at `@PreDestroy`/`Engine.close()`; daemon status is the factory's choice.

## Reasons

One explicit, engine-wide switch; zero allocation in steady state does not depend on a third-party executor; the user
still controls thread naming, priorities, daemon status and affinity through the factory.

## Consequences

Tests and tools that never configure workers run single-threaded, deterministic by construction. Hosts whose systems
share undeclared state must declare it as resources before workers are configured.

## Implementation (Milestone 11)

The scheduler is recorded in [parallel-scheduler](parallel-scheduler.md). Where it differs from this record:

- Chunk buffers are allocated on the loop thread, at engine build and when the matching table count grows, and padded,
  rather than each worker allocating its own.
- `Cursor`, public API, is not padded; `FalseSharingBenchmark` decides whether it needs a remedy.
- The machine measured is a Linux VM with 10 visible cores and no core types, so the gated participant counts are 1,
  2, 4 and 8.
- `EngineConfig.workers(factory)` / `workers(factory, count)` and `parallel(group, boolean)` are read through
  `ApiAccess`; `Engine` is `AutoCloseable`, `close()` an idempotent `@PreDestroy` that joins every worker.
