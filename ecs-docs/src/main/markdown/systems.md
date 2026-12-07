# Systems

## Declaring systems

There is no `@System` annotation: the name would shadow `java.lang.System` in every class that imports it. A system
is a method annotated in one of three ways:

- with a **group annotation**, an annotation type marked [`@GroupingAnnotation`](api:be.imgn.ecs.GroupingAnnotation),
  such as the shipped `@Update`;
- with a **phase annotation**, an annotation type marked [`@PhaseAnnotation`](api:be.imgn.ecs.PhaseAnnotation), such
  as the shipped `@PreUpdate`;
- with [`@Standalone`](api:be.imgn.ecs.Standalone), for a system outside every group, ticked through its handle.

A group annotation is an annotation type you declare, or a shipped one. Every method it marks is a system of that
group, and the annotation is the group's key:

```java
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Physics {}
```

```java
public class Movement {
    @Physics
    void move(Position position, @Read Velocity velocity, @Delta float delta) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }
}
```

A phase annotation names its group and where it runs within the group's tick, here after the main phase; its systems
belong to that group:

```java
@PhaseAnnotation(group = Physics.class, after = Physics.class)
@Target(ElementType.METHOD)
public @interface Settle {}
```

```java
public class Bounds {
    @Settle
    void clamp(Position position) {
        position.x(Math.clamp(position.x(), 0, 100));
        position.y(Math.clamp(position.y(), 0, 100));
    }
}
```

A standalone system belongs to no group:

```java
public class Teleports {
    @Standalone
    void home(Position position) {
        position.x(0);
        position.y(0);
    }
}
```

Ticking the group runs its phases in order; a standalone system runs only when its handle is ticked:

```java
// move, then clamp
engine.systems(Physics.class).tick(0.5f);
// runs only when ticked
engine.system(Teleports.class, "home").tick(0);
```

A method that carries system annotations, such as [`@Interval`](api:be.imgn.ecs.Interval), but none of the three is
not a system, and fails to compile:

```java invalid
public class Autosave {
    @Interval(5)
    void save() {}
}
```

```text
@Interval applies to systems, and save has no group, phase or @Standalone annotation: add one, or remove @Interval
```

## Parameters

A system's parameters say what it works on, and the processor checks each one. A per-entity system takes:

- **components**, the entity's own: an accessor component reads and writes its columns, a field component is copied in
  before the call and back after it. Mark a component [`@Read`](api:be.imgn.ecs.Read) when the system only reads it:
  a `@Read` field component is not copied back, and the engine knows the system leaves it alone.
- a `long` marked [`@EntityId`](api:be.imgn.ecs.EntityId), the handle of the entity the call is for;
- a `float` marked [`@Delta`](api:be.imgn.ecs.Delta), the delta given to the group's tick;
- [`Commands`](api:be.imgn.ecs.Commands) and [`Store`](api:be.imgn.ecs.Store) parameters, to change the world's
  structure and reach other entities' components: [Structural changes](structural-changes.md#commands);
- [`RelationStore`](api:be.imgn.ecs.RelationStore) parameters, a `Store` that also walks a relationship's sources:
  [Relationships](relationships.md);
- the [`World`](api:be.imgn.ecs.World), for what the other parameters don't cover, such as a handle's liveness;
- [`Query`](api:be.imgn.ecs.Query) parameters, to iterate another set of entities:
  [Query parameters](aspects-and-queries.md#query-parameters);
- provided values, read from another system: [Provided values](provided-values.md).

A component parameter marked `@Nullable` is optional: the system also runs for entities without it, and receives
`null` there ([Optional components](aspects-and-queries.md#optional-components)).

Here a system ages every entity with an `Age`, and records the destruction of the ones that reach three ticks:

```java
public class Lifetime {
    @Physics
    void age(Age age, @EntityId long entity, Commands commands) {
        age.ticks(age.ticks() + 1);
        if (age.ticks() == 3) {
            commands.destroy(entity);
        }
    }
}
```

The destruction is recorded, not applied: the world's structure does not change while a group ticks, and the
recorded changes are applied once the tick ends.

## System kinds

What a system runs over follows from its parameters and annotations; there is nothing else to declare.

### Per-entity systems

A system that requires components, through its component parameters or its aspect annotations, runs once per entity
that has them all. The generated code walks every table holding those components, row by row, and calls the method
with the row's components in place: no lookup, no allocation, no virtual dispatch per entity. `Lifetime.age` above,
and every system of [Declaring systems](#declaring-systems), are per-entity systems.

### No-entity and interval systems

A system that requires no component runs once per tick of its group. It takes no component and no `@EntityId`;
its other parameters are those of a per-entity system: `@Delta`, `World`, `Commands`, `Store`, `RelationStore` and
`Query` parameters, and provided values:

```java
@Physics
void count() {
    frames++;
}
```

[`@Interval`](api:be.imgn.ecs.Interval) runs a system, per-entity or not, at most once per tick, once its interval
has accumulated; its `@Delta` is then the interval, not the tick's delta:

```java
@Physics
@Interval(1)
void autosave(@Delta float delta) {
    saved += delta;
}
```

Each tick adds its delta to the system's accumulator, which is clamped to twice the interval: a long tick runs the
system once, not once per interval it covers, and the following ticks do not run it to catch up. With ticks of 0.5,
`autosave` runs every second tick, each time with a delta of 1.
