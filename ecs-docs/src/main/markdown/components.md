# Components

## Declaring components

A component is a small piece of data an entity holds: a position, a health bar, a marker. Mark a type with
[`@Component`](api:be.imgn.ecs.Component) and `ecs-processor` generates its storage. The type is an interface or a
class that is not `final`; what it stores are its *members*:

- its abstract **accessor pairs**, a getter `T x()` with a setter `void x(T)`;
- its instance **fields**, of any visibility, declared in it or inherited from a supertype that is not a component.

Both shapes are fully supported, and a class may mix them. They differ in speed, though, and accessors are the shape
to reach for first.

## Accessor components

An interface of accessor pairs is the preferred shape:

```java
@Component
public interface Position {
    float x();

    void x(float x);

    float y();

    void y(float y);
}
```

The processor implements the interface over the component's columns: `position.x()` reads the column of the row a
system is on, and `position.x(3)` writes it. Nothing is copied before or after a system call, so a system pays only
for the members it touches.

## Field components

A class with fields reads like a plain Java object:

```java
@Component
public class Health {
    public int current = 100;
    public int max = 100;
}
```

The fields are copied from the row into an instance before each system call, and back after it. That copy costs every
member on every call, whatever the system touches: in the latest measurements, a system updating two small components
ran 2.2 to 2.7 times faster with accessors than with fields, and one reading a component of 16 members more than a
hundred times faster. [Performance](performance.md#why-accessors-are-faster) has the measurements.

```java
public class Regeneration {
    @Regen
    void heal(Health health) {
        health.current = Math.min(health.max, health.current + 5);
    }
}
```

Fields suit components that systems rarely touch, or that already exist as classes. A `@Read` parameter is not
written back, so a system that only reads a field component pays the copy in one direction.

## Mixing both

An abstract class may store both: its abstract accessor pairs live in columns the accessors reach directly, and its
fields are copied around the call like a field component's.

```java
@Component
public abstract class Ship {
    public String name = "unnamed";

    public abstract float hull();

    public abstract void hull(float hull);
}
```

Concrete methods are left as written, so a component may carry helpers over its members.

## Tags

A component that stores nothing is a tag: an entity has it or not.

```java
@Component
public interface Frozen {}
```

A tag is added and removed with its class, and costs no column:

```java
world.add(ship, Frozen.class);
```

Systems select entities by tag through their aspect, with
[`@With`](aspects-and-queries.md#aspects) and its siblings, rather than as a parameter.

## Default values

A component's default value is what its no-argument constructor produces, field initializers included, and zeros for
an interface's accessors. [`world.newValue`](api:be.imgn.ecs.World) returns a detached value holding the defaults, to
fill in and add:

```java
var health = world.newValue(Health.class);
health.current = 40;
world.add(ship, health);
```

The world copies the value into the entity's row and keeps nothing, so one value can be filled and added again and
again. Each `newValue` call allocates, like `new`: call it at setup, not in a loop. Adding a component by its class,
`world.add(entity, Health.class)`, adds the defaults without a value.

A class without a no-argument constructor works too: the processor calls its only non-private constructor with zeros,
`false` and `null`.

## How components are stored

The world keeps one table per set of components: every entity with exactly `Position` and `Health` sits in the same
table. A table stores each member in a column of its own, a primitive array for primitive members, so a system walks
contiguous arrays and the JIT can keep the loop tight. Adding or removing a component moves the entity's row to the
table of its new set; tags count in the set, though they own no column.

Members are stored in a fixed layout order, not declaration order: by declaring type, the superclass chain first,
then within a type its fields by name, then its accessor pairs by name. Static fields are not stored.

## Snapshots and member types

Components are written to [snapshots](serialization.md#what-is-written) unless marked
`@Component(serialized = false)`. A serialized component's members are primitives, `String`, enums or entity
references; any other reference field is marked `transient`, which keeps it in its column but leaves it out of
snapshots:

```java
@Component
public class Cargo {
    public int mass;
    public transient List<String> manifest = List.of();
}
```

## What does not compile

The processor rejects what it cannot store, with a message naming the member. A `final` field cannot be copied back:

```java invalid
@Component
public class Armor {
    public final int rating = 3;
}
```

```text
A component cannot have a final instance field, since every instance holds the values of whichever entity it is placed on: remove final from Armor.rating
```

A record is final, and so is every enum:

```java invalid
@Component
public record Speed(float value) {}
```

```text
A component cannot be final, and the record Speed is implicitly final
```

A reference member of a serialized component must be serializable or `transient`:

```java invalid
@Component
public class Crew {
    public List<String> names = List.of();
}
```

```text
Crew.names: field of type java.util.List<java.lang.String> cannot be serialized; mark it transient or the component @Component(serialized = false)
```

A component must also not be generic, inner, local, sealed or private, nor extend another component; an abstract
method that is not an accessor pair, and a member whose name starts with `$`, are errors too.
