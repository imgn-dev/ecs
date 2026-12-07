# Parallelism

An engine runs every system on the thread that ticks, unless it is given worker threads. With workers, a group runs
the systems that cannot interfere with each other at the same time, and a system marked `@Parallel` splits its
entities across the threads. The results are the same as without workers: the same values, the same handles, the
same order for anything that depends on order.

## Workers

Workers come from a `ThreadFactory` given to the engine's configuration, which is bound in the injector:

```java
var threads = Thread.ofPlatform().name("ecs-worker-", 0).daemon(true).factory();
var config = EngineConfig.defaults().workers(threads);
```

```java
try (var injector = Injector.builder().bind(EngineConfig.class, config).build()) {
    var engine = injector.getInstance(Engine.class);
```

[`workers(factory)`](api:be.imgn.ecs.EngineConfig) creates one worker less than the processors available, since the
thread that ticks takes part too; `workers(factory, count)` sets the number, and a count of 0 is the same as no
factory. The factory must return new, unstarted platform threads: a virtual thread, a started one or `null` fails
engine build. The engine starts the workers when it is built and stops them when it is closed, which closing the
injector does; a tick after that throws `IllegalStateException`.

Providing the factory is also how an application accepts the parallel contract, [below](#the-parallel-contract).

## Between systems

In a group that runs in parallel, two systems may run at the same time unless they *conflict*: one writes something
the other reads or writes. The engine knows what a system touches from its signature:

- a component parameter writes its component, unless it is `@Read`;
- a `Store<C>` or a `RelationStore<C>` writes `C`, unless it is `@Read`;
- the components of its aspect and of its `Query` parameters are read;
- a provided value is written by its provider and read by its consumers.

Conflicting systems run one after the other, in the group's [defined order](scheduling.md#the-defined-order); the
others overlap. Here `move` writes `Position` and `bleed` writes `Health`, so with workers they run side by side:

```java
public class Movement {
    @Sim
    void move(Position position, @Read Velocity velocity, @Delta float delta) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }
}
```

Two systems of the same host always conflict, since they share the host's state. A `@Flush` system is a barrier:
every system before it in the defined order has finished when it runs, and none after it has started. Observers
released by a flush never run beside a system or another observer.

Every group runs in parallel when there are workers, except a group declared otherwise; the shipped `@Render` is
declared that way, so rendering stays on the thread that ticks:

```java
@GroupingAnnotation(parallel = false)
@Target(ElementType.METHOD)
public @interface Draw {}
```

`EngineConfig.parallel(group, parallel)` overrides what a group declares: `false` keeps a group on the thread that
ticks, for instance while a problem is investigated, and its `@Parallel` systems still split their rows.

## Declaring access

The engine cannot see state outside the world: a service injected into two hosts, a cache, a file. A system declares
it with [`@Reads`](api:be.imgn.ecs.Reads) and [`@Writes`](api:be.imgn.ecs.Writes), naming any class as the key:

```java
@Sim
@Writes(ScoreBoard.class)
void count(@Read Health health) {
    board.add(health.points());
}
```

```java
@Sim
@After(Scoring.class)
@Reads(ScoreBoard.class)
void publish() {
    board.publish();
}
```

The keys conflict like components: `count` and `publish` never overlap, and `publish` still runs after `count`, as
`@After` asks. A system with no entity, like `publish`, touches nothing the engine can see, so it is exclusive,
conflicting with every system of its group, until it declares its access; `@Reads({})` declares that it touches
nothing.

## The parallel contract

What a system shares without declaring it is a data race. Two systems that write the same service field without a
key in common run at the same time, and nothing detects it: the result is simply wrong, now and then. The same
holds for a `Store` or a `Commands` kept in a host field and used by another system.

So declare every piece of shared state with `@Reads` or `@Writes`, and keep stores and buffers to the system they
were given to. Code that follows this contract gives the same results with and without workers, which makes a run
without workers the reference to test against.

## Inside a system

[`@Parallel`](api:be.imgn.ecs.Parallel) splits a per-entity system's rows across the workers and the thread that
ticks:

```java
public class Wounds {
    @Sim
    @Parallel
    void bleed(Health health, @EntityId long entity, Commands commands) {
        health.points(health.points() - 1);
        if (health.points() <= 0) {
            commands.destroy(entity);
        }
    }
}
```

Each tick, the rows of the matching tables are cut into chunks that never cross a table, and each thread runs its
chunks with an instance of the system of its own. Every chunk records into a buffer of its own, and the flush applies
the buffers in chunk order, which is the order of the rows: the entities destroyed, and the handles of the entities
created, are those a sequential run gives, whichever thread ran which chunk.

The host is shared by every chunk, so the method must be safe to call from several threads at once: it must not
write host state another chunk reads or writes. A writable store would let a chunk write any entity, including rows
another chunk is running, so it is a compile error:

```java invalid
public class Splitter {
    @Sim
    @Parallel
    void repair(@Read Velocity velocity, Store<Health> healths) {}
}
```

```text
The chunks of the @Parallel system repair run at once on several threads, and the writable Store<Health> healths would let them write any entity: make it @Read, or remove @Parallel
```

`@Parallel` works in any group, parallel or not, and in a system's own tick. Without workers, the system runs on the
thread that ticks, in row order. A system with no entity has nothing to split, so `@Parallel` on it is a compile
error.

## When a system fails

A system that throws on a worker ends the tick as it would on the thread that ticks: the systems not started yet do
not run, the changes recorded since the last flush point are discarded, and the exception propagates from `tick`. If
several systems or chunks throw in the same tick, the first is rethrown with the others added as suppressed
exceptions. The next tick runs normally.
