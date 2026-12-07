# Scheduling

## Groups and phases

Systems run in groups: ticking a group runs its systems one after the other, in its defined order. A group is keyed
by its annotation, and a phase places systems before or after the group's main phase.

There is no `@System` annotation: the name would shadow `java.lang.System` in every class that imports it. A system
is a method annotated in one of three ways: with a group annotation, an annotation type marked
[`@GroupingAnnotation`](api:be.imgn.ecs.GroupingAnnotation) such as the shipped `@Update`; with a phase annotation,
an annotation type marked [`@PhaseAnnotation`](api:be.imgn.ecs.PhaseAnnotation) such as the shipped `@PreUpdate`; or
with [`@Standalone`](api:be.imgn.ecs.Standalone), for a system outside every group.
[Declaring systems](systems.md#declaring-systems) shows each way.

A group annotation declares a group; a phase annotation declares a phase of one, placed with `before` and `after`
relative to the group's main phase or to other phases of the same group:

```java
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Simulation {}
```

```java
@PhaseAnnotation(group = Simulation.class, before = Simulation.class)
@Target(ElementType.METHOD)
public @interface Sense {}
```

`engine.systems(Simulation.class)` returns the whole group, every phase included, and its `tick` runs the `@Sense`
systems before the `@Simulation` ones. A phase is part of its group's tick, not a group of its own:
`engine.systems(Sense.class)` throws `IllegalArgumentException`. A phase with no system still orders the phases on
either side of it, and two phases with no order between them impose none on their systems.

## The shipped lifecycle

`ecs` ships two groups, each with a phase before and after its main phase:

- [`@Update`](api:be.imgn.ecs.Update), with [`@PreUpdate`](api:be.imgn.ecs.PreUpdate) and
  [`@PostUpdate`](api:be.imgn.ecs.PostUpdate): the simulation, at its own rate;
- [`@Render`](api:be.imgn.ecs.Render), with [`@PreRender`](api:be.imgn.ecs.PreRender) and
  [`@PostRender`](api:be.imgn.ecs.PostRender): drawing, once per frame. `@Render` is declared
  `@GroupingAnnotation(parallel = false)`: with [worker threads](parallelism.md#between-systems), its systems still
  run on the thread that ticks it, as rendering APIs need.

They are declared exactly like your own groups, and get no special treatment. A game loop ticks each at its rate:

```java
var update = engine.systems(Update.class);
var render = engine.systems(Render.class);
while (running.getAsBoolean()) {
    update.tick(1 / 60f);
    render.tick(1 / 60f);
}
```

Look the groups up once: `systems` is a lookup, `tick` is the hot path. Your own phases join a shipped group like any
other, here after `@PostUpdate`:

```java
@PhaseAnnotation(group = Update.class, after = PostUpdate.class)
@Target(ElementType.METHOD)
public @interface LateUpdate {}
```

A tick of `@Update` then runs the `@PreUpdate`, `@Update`, `@PostUpdate` and `@LateUpdate` systems, in that order.

## The defined order

The systems of a group always run in the same order, its *defined order*, computed once when the engine is built:

1. every phase runs before the phases it is `before`, and after the ones it is `after`;
2. every [`@Before`](api:be.imgn.ecs.Before) and [`@After`](api:be.imgn.ecs.After) constraint holds;
3. among the systems free to run next, the one whose class has the lowest binary name runs first, then the one
   declared first in that class.

The order depends on names and declaration order only, never on hash codes or class-path order: two runs of the same
program, on any JVM, tick their systems in the same order. That makes a game replayable and a bug reproducible. It
also means an unconstrained system's place can change when a class is renamed; when the order matters, say so with a
constraint.

## Before and after

`@Before` and `@After` take three forms:

- `@Before(Motion.class)`: before every system of `Motion` in the same group and phase;
- `@Before(value = Motion.class, method = "move")`: before that precise system, in any phase of the group;
- `@Before(method = "detect")`: before that system of the same class.

```java
@Simulation
@Before(Motion.class)
void steer(@Read Body body) {
    journal.add("Steering.steer");
}
```

```java
@Simulation
@After(method = "detect")
void resolve(@Read Body body) {
    journal.add("Collisions.resolve");
}

@Simulation
@After(Motion.class)
void detect(@Read Body body) {
    journal.add("Collisions.detect");
}
```

By name alone, `Collisions` would run first and `Steering` last. With the constraints, a tick of `@Simulation` runs
`Sensors.scan` in the `@Sense` phase, then `Steering.steer`, `Motion.move`, `Motion.drag`, `Collisions.detect` and
`Collisions.resolve`.

Constraints name their targets by binary name, so a constraint on a class whose module is absent from the engine has
no effect: a mod can order itself against systems that may not be there. The processor checks every constraint it can
see, and the engine checks them again when it is built, across modules. A target method that does not exist, a
target in another group, and a cycle of constraints or phases are errors; a cycle's message names every system and
phase of it.
