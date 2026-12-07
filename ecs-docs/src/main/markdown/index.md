# ecs

ecs is an entity component system for Java 25. An entity is a handle; its components are small data types stored
column by column, one table per set of components, so that a system walks contiguous arrays. Systems are plain
methods: an annotation processor turns each into a loop over the matching tables, and
[inject](https://imgn.dev/inject/) wires them together. Once warmed up, ticking a group allocates nothing.

## Setup

Add the library, and both annotation processors to the compiler: `ecs-processor` generates the components' storage
and the systems' loops, and `inject-processor` the wiring.

```xml
<dependency>
    <groupId>be.imgn.ecs</groupId>
    <artifactId>ecs</artifactId>
    <version>${ecs.version}</version>
</dependency>
```

```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-compiler-plugin</artifactId>
    <configuration>
        <annotationProcessorPaths>
            <path>
                <groupId>be.imgn.ecs</groupId>
                <artifactId>ecs-processor</artifactId>
                <version>${ecs.version}</version>
            </path>
            <path>
                <groupId>be.imgn.inject</groupId>
                <artifactId>inject-processor</artifactId>
                <version>${inject.version}</version>
            </path>
        </annotationProcessorPaths>
    </configuration>
</plugin>
```

Both processors read every annotation and claim none, so that each sees them all; with `-Xlint:all`, add
`-Xlint:-processing` to keep javac from reporting them as unclaimed.

On the module path, a module that exports a package holding components or systems requires `be.imgn.ecs`
transitively: the classes generated beside them are public and use its types. With `-Xlint:all`, a public host class
in such a package declares its constructor, since javac reports a default constructor of an exported class.
inject finds the generated factories through `ServiceLoader`, so the module also lists them in `provides` directives,
or lets the `register-factories` goal of `inject-maven-plugin` add them to the compiled descriptor, as
[the module path](modularity.md#the-module-path) describes; without them, inject finds none of the module's systems.

```java
module game {
    requires transitive be.imgn.ecs;

    exports game.ships;
}
```

## Quick start

A component is an interface of accessor pairs, marked [`@Component`](api:be.imgn.ecs.Component):

```java
@Component
public interface Position {
    float x();

    void x(float x);

    float y();

    void y(float y);
}
```

```java
@Component
public interface Velocity {
    float dx();

    void dx(float dx);

    float dy();

    void dy(float dy);
}
```

A system is a method of a class, its host. `move` runs once per entity that has both a `Position` and a
`Velocity`, in the shipped [`@Update`](api:be.imgn.ecs.Update) group; [`@Read`](api:be.imgn.ecs.Read) says it
only reads the velocity, and [`@Delta`](api:be.imgn.ecs.Delta) passes the tick's delta:

```java
public class Movement {
    @Update
    void move(Position position, @Read Velocity velocity, @Delta float delta) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }
}
```

There is no `@System` annotation: the name would shadow `java.lang.System` in every class that imports it. A system
is a method annotated in one of three ways: with a group annotation, an annotation type marked
[`@GroupingAnnotation`](api:be.imgn.ecs.GroupingAnnotation) such as the shipped `@Update`; with a phase annotation,
an annotation type marked [`@PhaseAnnotation`](api:be.imgn.ecs.PhaseAnnotation) such as the shipped `@PreUpdate`; or
with [`@Standalone`](api:be.imgn.ecs.Standalone), for a system outside every group.
[Declaring systems](systems.md#declaring-systems) shows each way.

The injector builds the [`Engine`](api:be.imgn.ecs.Engine), with every system compiled in the application, and its
[`World`](api:be.imgn.ecs.World), which holds the entities. Ticking the `@Update` group moves the ship:

```java
try (var injector = Injector.create()) {
    var engine = injector.getInstance(Engine.class);
    var world = engine.world();

    var ship = world.create();
    world.add(ship, Position.class);
    var velocity = world.newValue(Velocity.class);
    velocity.dx(2);
    velocity.dy(1);
    world.add(ship, velocity);

    engine.systems(Update.class).tick(0.5f);

    var position = world.newValue(Position.class);
    world.store(Position.class).read(ship, position);
    // x() is 1, y() is 0.5
    return position;
}
```

## Where next

[Components](components.md) covers both component shapes, [Systems](systems.md) the parameters a system takes, and
[The world](world.md) entities and their components. [Questions](questions.md) answers what users ask first.
