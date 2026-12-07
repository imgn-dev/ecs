# The parallel scheduler: one engine-wide tick, a reduced graph, padded per-participant state

**Status:** accepted (Milestone 11; the owner delegated every decision on 2026-12-07)

## Context

[worker-threads](worker-threads.md) switches parallelism on with a user-provided `ThreadFactory`, and
[scheduling](scheduling.md) makes every group a graph of ordering and conflict edges. Milestone 11 had to decide how
that graph runs on the loop thread and the workers without allocating, without a lock, and without slowing the
sequential path every engine without workers takes.

## Decision

- **One scheduler per engine** (`ParallelTick`), shared by its parallel groups and by the one-node ticks of `@Parallel`
  systems in sequential groups and own ticks. A tick writes the current graph, the delta and a new epoch, resets the
  predecessor counts, the ready queue, the remaining counter and the chunk registry, then opens the join word: that
  release publishes everything the participants read.
- **The graph keeps its keyless phase entry and exit nodes**, so a phase boundary costs `n + m` edges, not `n × m`.
  Conflict edges are added in defined order and the graph is reduced transitively at engine build. Keyless nodes are
  completed inline by the participant that releases them. Nothing is woken while the thread that ticks completes the
  keyless roots: the opening wakes `k - 1` parked participants for the `k` nodes queued once the tick is open.
- **Waking.** Publishing `k` nodes, or opening a node of `c` chunks, wakes `k - 1` (or `c - 1`) parked participants,
  the publisher taking one itself. A worker leaves the tick before it parks and joins again by compare-and-set, so the
  end of a tick waits for no unpark. Parked slots are read and written with volatile access on both sides.
- **Failures** are caught through a reused `FutureTask` (`Guard`, since the parent's Checkstyle forbids broad catches):
  the first one recorded is rethrown on the thread that ticks, the others suppressed, one instance recorded twice
  reported once; every slot is cleared before anything can throw.
- **Workers are started one at a time at engine build**, each creating its instances of every `@Parallel` system on
  its own thread; a build failing once workers run stops and joins them.
- **Chunks** of `max(1024, ceil(R / 4P))` rows never cross a table; chunk buffers are allocated on the loop thread at
  engine build and when the matching table count grows (vision §7.11 says each worker allocates its own: the buffers
  are padded instead, and grow to the system's largest tick volume).
- **The change counter has two modes**, a plain increment without workers and a `getAndAdd` with them, chosen once at
  engine build: `ChangeCounter.advance` branches on a plain field that never changes after build, which the JIT
  predicts. `SystemGroupImpl.tick` reads its `runner` field (null without workers) once per tick before its unchanged
  loop. Both cost one predictable branch, measured by the non-regression runs.
- **Padding.** Every runtime object written by one participant per hand-off sits alone on its cache lines: a
  `LeftPadding` superclass of 128 `byte` fields before the hot fields and a final padding subclass of 144 after (the
  counter, the join word, the queue indices, the per-participant step, each command buffer and query state, every
  system class). The guard's `FutureTask` can only be padded after its fields. The padding classes live in
  `src/padded/java`; `-Punpadded` swaps in field-less versions under `target/unpadded`, never installed or deployed, to
  measure what the padding gains. A JOL test checks the layout with default and compact object headers.
- **Unpark counting.** The scheduler counts unparks for the tests of the wake rule; the count is written only when a
  participant is actually woken, next to an `unpark` that costs far more, and never on a path that wakes nobody.
- **Var-handle calls are linked when the engine is built.** A call through a var handle is linked the first time it
  runs, and linking allocates on the thread that runs it. The parked slots, the join word, the padded int cells and
  the atomic change counter each go through one small method per access mode, and each class runs every one of them
  once in its static initializer, so a rare path of a tick (a park, a rejoin, an abandoned chunk) never links a call
  on a worker. Otherwise such a first run reads as hundreds of bytes on a worker in the zero-allocation tests.
- **Measuring host.** The build runs in a Linux VM where `nproc` is 10 and no core types are visible: C = 10, and the
  gated participant counts are 1, 2, 4 and 8 (the milestone reads C on the host).

## Reasons

A single scheduler keeps per-engine state in one place and lets one-node ticks reuse it. Keyless nodes keep the graph
small; waking `k - 1` and leaving before parking keep small groups and ticks after a gap fast. Padding objects rather
than allocating them on their owners' threads survives garbage collection moving them.

## Consequences

- The sequential path pays one field read per group tick and one branch per counter advance.
- `Cursor` is public API and not padded. `FalseSharingBenchmark` meets its gate in every G1 cell; its one Parallel
  collector cell below the gate is not false sharing, since the unpadded build degrades less
  ([benchmark-criteria](benchmark-criteria.md)), so no remedy is added.
- `MIN_CHUNK_ROWS` (1,024) and the spin bound (2^12) stay as they are: with them a parallel `move` pays from about
  10k entities, coordination costs 2.9 to 5.4 µs back to back and 16 to 22 µs after a gap, and the price of workers
  on a small group is not measurable ([results](../benchmarks/milestone-11-13.md)).
- Padding stays: the padded build is faster than the unpadded one in several cells, by up to 1.37 times under the
  Parallel collector.
