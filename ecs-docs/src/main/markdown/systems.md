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

This page is being written.
