# Performance

ecs aims at two things: a system's generated loop runs as fast as a loop written by hand over the same storage, and
a game in steady state allocates nothing. Each milestone measures the first with JMH benchmarks, and every build
checks the second with tests that count allocated bytes exactly. The numbers below come from an Apple silicon machine
(aarch64, NEON) running JDK 25 in a Linux VM; x86-64 has not been measured yet.

## What the engine costs

Each benchmark runs the library against a baseline written by hand over the same columns, the loop a careful
programmer would write without ecs, and gates on the ratio:

| What is measured | Library / hand-written |
|---|---:|
| A system over 10,000 to 1,000,000 entities, two components | 0.98 to 1.06 |
| The same over entities spread across many tables | 0.91 to 1.03 |
| Components of many members, or of every member type | 0.96 to 1.12 |
| Reading and writing other entities' components through a store | 0.97 to 1.00 |
| A group of 64 systems with no entity, per system dispatched | 1.00 (3.1 ns per system) |
| Interval systems and phased groups | 0.97 to 1.10 |

Two costs are deliberately higher. Applying structural changes runs at about half the speed of a hand-written
apply: 0.51 of it with 1 % of the entities changing per tick, 0.43 with 10 %, because a buffer replays recorded
operations instead of knowing them in advance. Scanning a query through a cursor runs at 0.15 to 0.30 of a counted
loop, because the cursor keeps its position in an object the compiler cannot turn into a loop counter. Queries are
meant for lookups and for code between ticks; the bulk of the work belongs in systems, whose loops are generated.

Computing a group's order is not on the hot path but is measured too: 3 ms for 10,000 systems.

**Pending:** the measurements of Milestones 5 to 13 (handles, provided values, change detection, observers,
relationships, templates, parallelism, serialization, several engines) are added when their benchmark runs complete.

The full reports are in the repository:

- [Milestone 1](https://github.com/imgn-dev/ecs/blob/main/docs/benchmarks/milestone-1.md)
- [Milestone 2](https://github.com/imgn-dev/ecs/blob/main/docs/benchmarks/milestone-2.md)
- [Milestone 3](https://github.com/imgn-dev/ecs/blob/main/docs/benchmarks/milestone-3.md)
- [Milestone 4](https://github.com/imgn-dev/ecs/blob/main/docs/benchmarks/milestone-4.md)
- [The criteria](https://github.com/imgn-dev/ecs/blob/main/docs/decisions/benchmark-criteria.md),
  where every threshold comes from

## Why accessors are faster

A component declared as accessors, `float x()` with `void x(float)`, is implemented by generated code directly on
its columns: `x()` reads `column[row]`, `x(float)` writes it, and nothing else happens. A component declared with
fields is a plain object, so before each call the generated code copies the row's values into it, and after the call
it copies them back. The copy costs every member, whether the system uses it or not.

Measured on the same systems, accessor components run faster than field components:

| System | Accessors / fields |
|---|---:|
| Two small components, one table | 2.6 to 3.5 times |
| Two small components, many tables | 1.9 to 2.2 times |
| A component with members of every type | 5.6 to 5.7 times |
| A component of 16 members, one read, with another component written | 117 to 126 times |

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
before it counts. Each step also reruns earlier benchmarks against the previous build, so a change that slows an
older path is caught.

Allocation is not taken from JMH's profiler, which counts JMH's own threads too, but from the exact per-thread tests
that run in every build.
