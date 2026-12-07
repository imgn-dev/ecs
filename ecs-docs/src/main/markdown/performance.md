# Performance

ecs aims at two things: a system's generated loop runs as fast as a loop written by hand over the same storage, and
a game in steady state allocates nothing. Each milestone measures the first with JMH benchmarks, and every build
checks the second with tests that count allocated bytes exactly. The numbers below come from an Apple silicon machine
(aarch64, NEON) running JDK 25 in a Linux VM with 10 virtual cores; x86-64 has not been measured yet. Each table names
the report its numbers come from; the reports are listed at the end of the page.

## What the engine costs

Each benchmark runs the library against a baseline written by hand over the same columns, the loop a careful
programmer would write without ecs, and gates on the ratio. Above 1, the library is faster. In accessor shape:

| What is measured | Library / hand-written | Report |
|---|---:|---|
| A system over 10,000 to 1,000,000 entities, two components | 1.00 to 1.01 | Milestones 5–10, run 4 |
| The same in a group of three phases | 1.00 to 1.01 | Milestones 5–10, run 4 |
| The same over entities spread across many tables | 0.94 to 1.00 | Milestone 4, run 2 |
| Components of many members, or of every member type | 1.00 to 1.05 | Milestone 4, run 2; Milestones 5–10, run 4 |
| Reading and writing other entities' components through a store | 0.91 to 1.21 | Milestone 4, run 2 |
| Aspects, optional components, `count` and `contains` | 0.94 to 1.10 | Milestone 4, run 2; Milestones 5–10, run 3 |
| Interval systems | 0.98 to 1.03 | Milestone 4, run 2; Milestones 5–10, run 4 |
| A group of 64 systems with no entity, per system dispatched | 0.89 (3.6 ns against 3.2 ns) | Milestone 4, run 2 |
| Provided values read by a system | 0.91 to 1.07 | Milestones 5–10, run 2 |
| Iterating entities that hold a relationship | 0.96 to 1.01 | Milestones 5–10, run 2 |
| A `@Changed` system when nothing changed | about 16,000 times faster than visiting every row | Milestones 5–10, run 2 |
| A `@Changed` system over sparse changes | 0.97 | Milestones 5–10, run 2 |
| Destroying entities that no observer watches | 1.00 | Milestones 11–13, sweep |
| An inactive system in a group | 0.23 ns per tick | Milestones 5–10, run 2 |

The field shape runs at 0.97 to 3.1 times its own hand-written baseline, above it in most cells: both copy rows into
an object, and the generated code lets the compiler keep more of that copy out of the loop.

Computing a group's order is not on the hot path but is measured too: 3.8 ms for 10,000 systems, 12.5 ms when provided
values add their edges (Milestones 11–13, sweep). Building an engine of 100 hosts with three systems each takes 93 ms
and allocates about 1 MB (Milestones 11–13, Milestone 13).

## Where the engine is slower

Some paths are measurably slower than code written by hand, because they do work the hand-written baselines skip.
They are the paths meant for changes, lookups and code between ticks, not for the bulk of a tick:

| What is measured | Library / hand-written | Report |
|---|---:|---|
| Applying structural changes, 1 % and 10 % of the entities per tick | 0.52 and 0.42 | Milestones 11–13, sweep |
| A group whose systems record no command, against one without buffers | 0.91 | Milestones 11–13, sweep |
| Scanning a query through a cursor | 0.15 to 0.28 | Milestones 11–13, sweep |
| A query filtered on changes, scanned through a cursor | 0.36 to 0.44 | Milestones 5–10, run 2 |
| Writing a tracked component through a store | 0.42 to 0.44 | Milestones 5–10, run 2 |
| A system writing a tracked component, against the same stamping by hand | 0.85 to 1.00 | Milestones 5–10, run 2 |
| A tracked writer against an untracked one | 0.23 to 0.40 | Milestones 5–10, run 2 |
| Adds and removes that observers watch, with a cascade | 0.21 to 0.26 | Milestones 5–10, run 2 |
| Observed `World` calls between ticks | 0.09 | Milestones 5–10, run 2 |
| Walking and re-parenting relationships | 0.28 to 0.49 | Milestones 5–10, run 2 |
| Destroying targets with relationship policies | 0.10 to 0.17 | Milestones 5–10, run 2 |
| Spawning templates, through commands or between ticks | 0.27 to 0.39 | Milestones 5–10, run 2; Milestones 11–13, sweep |

The reasons, from the benchmarks' write-up:

- **Structural changes** go through a buffer. The library records each change, checks that the system may record it,
  resolves provisional handles when the buffer is applied, finds or builds the target table, copies through the
  component's descriptor, links relationships, writes change stamps and batches observers' events by round. The
  hand-written baselines apply each change straight to the tables, knowing in advance what it is. Every feature that
  watches a change (observers, relationships, tracking) adds its own step; none of them costs anything when nothing
  uses it.
- **Store calls** check the world's state and look the entity's record up on every call, where the baselines index
  their arrays. A relationship walk is a store call per step.
- **Cursors** keep their position in an object the compiler cannot turn into a loop counter. A system's generated
  loop has no such cost, which is why queries are for lookups and for code between ticks.
- **Tracking** a written component saves and compares each row's members and writes stamps: about four times the cost
  of a loop writing two floats, which is why only components something watches are tracked.
- **A spawn** lands an entity in its final table in one move, as a buffered create with its adds already does, so it
  saves the per-component copies more than the move: 1.06 to 1.11 times as fast as creating and adding.

## Parallelism

With 8 workers on the 10-core machine (Milestones 11–13, Milestone 11):

| Workload | Speed-up, accessor / field |
|---|---:|
| A heavy `@Parallel` system (16 multiply-adds per entity), 1,000,000 entities | 5.9 / 5.6 |
| The same, 100,000 entities | 3.1 / 3.9 |
| A light `@Parallel` system (`move`), 1,000,000 entities | 1.5 / 5.0 |
| 16 independent systems, 100,000 entities | 6.8 |
| 4 chains of 4 dependent systems | 3.5 |

The light accessor system saturates the machine's memory bandwidth from two workers on, as its hand-written parallel
baseline does. Handing a tick to the workers costs 2.9 µs with 4 workers and 5.4 µs with 8 when ticks follow each
other, and 16 to 22 µs after a pause long enough for the workers to park. A parallel `move` pays from about 10,000
entities on: below that, the hand-off costs more than the work it shares. The engine's own speed-up, measured against
its sequential tick, stays within 4 % of the hand-written parallel loop's, or above it, in every cell.

Two engines ticked on two threads scale exactly as two hand-written loops do (Milestones 11–13, Milestone 13): the
engines share no state.

## Snapshots

A world of 1,000,000 entities writes its snapshot in about 66 ms and loads it into an emptied world in about 85 ms,
in both shapes (Milestones 11–13, Milestone 12). Writing runs at 0.90 to 1.03 of a codec written by hand for the same
bytes. Loading runs at 0.69 to 0.86 of it: the load matches the snapshot's catalogue against the world's components by
name, and fills defaults and entity records the hand-written reader already has. Loading into a world that already
holds entities, or from components that changed since the snapshot was written, costs about the same.

## Why accessors are faster

A component declared as accessors, `float x()` with `void x(float)`, is implemented by generated code directly on
its columns: `x()` reads `column[row]`, `x(float)` writes it, and nothing else happens. A component declared with
fields is a plain object, so before each call the generated code copies the row's values into it, and after the call
it copies them back. The copy costs every member, whether the system uses it or not.

Measured on the same systems, accessor components run faster than field components (Milestone 4, run 2):

| System | Accessors / fields |
|---|---:|
| Two small components, one table | 2.2 to 2.7 times |
| Two small components, many tables | 1.7 to 2.0 times |
| A component with members of every type | 1.8 times |
| A component of 16 members, one read, with another component written | 108 to 125 times |

The first measurement of the two shapes, before the library was built on them, gave a weighted advantage of 3.4 for
accessors, as the [spike report](https://github.com/imgn-dev/ecs/blob/main/docs/benchmarks/milestone-1-spike.md) details.
That is why the guide leads with [accessor components](components.md#accessor-components). Field components stay
fully supported: where a system runs rarely, or a component has few members, the copy costs little, and a plain
class may be the clearer choice.

## Zero allocation

In steady state, a tick allocates nothing: the generated loops, reading and writing components, recording and
applying commands, pooled cursors, `count` and `contains`, observers' batches and the workers' hand-offs all reuse
what they created on their first use. Buffers grow to the largest volume a tick needed and keep that capacity. A
world writes its second snapshot without allocating.

What does allocate is setup and growth: building the engine and its queries, a table for a combination of
components seen for the first time, a buffer or a column that grows past its capacity, building a template, loading
a snapshot. A game that reaches a steady state stops allocating, and a call to `world.trim()` between levels gives
back what a peak grew.

The tests check this exactly. They run a workload covering each feature for thousands of ticks, then count the bytes
every thread of the engine allocated over many more, through the JVM's per-thread allocation counter: the expected
count is zero, not "small". Code in systems keeps that property by avoiding what allocates in plain Java: boxing,
capturing lambdas, iterators over collections, and values made per call where one made in the host's constructor
with `world.newValue` can be reused.

## How it is measured

The benchmarks live in the `ecs-benchmarks` module. Each compares a library method with two baselines: one written
by hand over the same storage and component shape, which the gates use, and an idiomatic loop over plain arrays,
reported for reference. Ratios come with JMH's error, and a ratio within its error of a threshold is measured again
before it counts. Each milestone also reruns earlier benchmarks against the previous build, so a change that slows an
older path is caught. On this virtual machine, some JMH forks run loops over 10,000 entities many times slower, the
hand-written ones included; the reports mark those cells and rely on the larger sizes.

Allocation is not taken from JMH's profiler, which counts JMH's own threads too, but from the exact per-thread tests
that run in every build.

The full reports are in the repository:

- [Milestone 1](https://github.com/imgn-dev/ecs/blob/main/docs/benchmarks/milestone-1.md),
  [Milestone 2](https://github.com/imgn-dev/ecs/blob/main/docs/benchmarks/milestone-2.md),
  [Milestone 3](https://github.com/imgn-dev/ecs/blob/main/docs/benchmarks/milestone-3.md) and
  [Milestone 4](https://github.com/imgn-dev/ecs/blob/main/docs/benchmarks/milestone-4.md), whose run 2 reran the
  first four milestones' benchmarks on the code of Milestones 5 to 8
- [Milestones 5 to 10](https://github.com/imgn-dev/ecs/blob/main/docs/benchmarks/milestone-5-10.md), whose run 4
  measured the generated loop after its last change
- [Milestones 11 to 13](https://github.com/imgn-dev/ecs/blob/main/docs/benchmarks/milestone-11-13.md), with the sweep
  of every earlier benchmark
- [The criteria](https://github.com/imgn-dev/ecs/blob/main/docs/decisions/benchmark-criteria.md), where every
  threshold comes from, and why some are set below the first goal
