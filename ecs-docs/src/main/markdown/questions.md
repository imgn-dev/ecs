# Questions

## Where is `@System`?

There is no `@System` annotation: the name would shadow `java.lang.System` in every class that imports it. A system
is a method annotated in one of three ways: with a group annotation, an annotation type marked
[`@GroupingAnnotation`](api:be.imgn.ecs.GroupingAnnotation) such as the shipped `@Update`; with a phase annotation,
an annotation type marked [`@PhaseAnnotation`](api:be.imgn.ecs.PhaseAnnotation) such as the shipped `@PreUpdate`; or
with [`@Standalone`](api:be.imgn.ecs.Standalone), for a system outside every group.
[Declaring systems](systems.md#declaring-systems) shows each way.

## Why does my system not run?

A system runs when its group is ticked and, for a per-entity system, it has rows to run on; a no-entity system runs
once per tick of its group whatever the world holds. Check, in that order:

- that something calls `tick` on its group, `engine.systems(G).tick(delta)`; a phase runs with its group, a
  standalone system only through its handle ([scheduling](scheduling.md#groups-and-phases));
- that entities have every component its parameters and its aspect require, and none it excludes
  ([aspects](aspects-and-queries.md#aspects));
- that it is active ([handles and activation](handles-and-activation.md#activation)), and for an interval system,
  that its interval has elapsed;
- that the engine built it: a [filter](modularity.md#filters) or an inject condition may have left its host out.
  `engine.hasSystem(Host.class, "method")` answers that one.

## Why can a system not add a component directly?

Adding and removing components moves rows between tables, and the tables are what the running systems iterate. So
during a tick the structure is frozen, and a system records its changes on its `Commands`, applied when the group's
tick ends or at a flush point ([structural changes](structural-changes.md#commands)). Values are never frozen: a
system writes the components it is given, and reaches other entities' through a store.

## Can I keep a component I was given?

No. A component parameter is a view placed on one row for one call: kept in a field, it shows whichever row it is
placed on next, or nothing at all. Keep the entity's handle instead, and read the component when it is needed,
through a store into a value of your own ([reading and writing values](world.md#reading-and-writing-values)).

## Why can a component not be a record or a final class?

The engine stores a component's values in columns and generates a subclass that reads and writes them: an accessor
interface or class is implemented over the columns, and a class with fields is filled from them. A `final` class, a
record or an enum cannot be extended, so it is a compile error, with the others listed in
[what does not compile](components.md#what-does-not-compile).

## Accessors or fields?

Accessors, in the systems that run every frame: they read and write the columns directly, where a class with fields
is copied in and out around every call. [Performance](performance.md#why-accessors-are-faster) has the measurements.
Fields are fully supported and read more naturally; they suit components that only rare systems touch.

## Why did engine build fail with "recompile"?

A system was compiled against another version of a component than the one on the path, so the layouts disagree, or
the component is missing. The message names the system, its module and what to recompile
([several modules](modularity.md#several-modules)).

## Is ecs thread-safe?

An engine is used from one thread at a time: the thread that ticks it, which also runs the code between ticks. Its
workers are its own business, and with them a group's systems run in parallel under a contract that keeps the results
those of a sequential run ([the parallel contract](parallelism.md#the-parallel-contract)). Two engines, each ticked
from its own thread, share nothing.

## Can the workers be virtual threads?

No. The engine keeps its workers for its whole life and parks and wakes them itself on every hand-off of a tick; it
requires platform threads, new and not started, and fails to build with anything else
([workers](parallelism.md#workers)).

## How do I save a game?

Write a snapshot of the world between ticks, and read it back into an empty world: entities keep their handles, and
components that changed since are matched by name ([snapshots](serialization.md#snapshots)).

## How do I test a system?

Build a small engine holding only its host with `ecs-testing`, tick it, and assert on the world
([testing](testing.md#testing-systems)).
