# imgn ecs

An entity component system for Java 25 or later. An entity is a handle; its components are small data types stored
column by column, one table per set of components, so that a system walks contiguous arrays. Systems are plain
methods: an annotation processor turns each into a loop over the matching tables, and
[inject](https://imgn.dev/inject/) wires them together. Once warmed up, ticking a group allocates nothing.

Guide: [imgn.dev/ecs](https://imgn.dev/ecs/). API documentation:
[latest](https://imgn.dev/ecs/api/latest/), or
[every released version](https://imgn.dev/ecs/api/).

## Artifacts

| Artifact        | Module                  | What it does                                                    |
|-----------------|-------------------------|-----------------------------------------------------------------|
| `ecs`           | `be.imgn.ecs`           | The annotations, the engine and the world                       |
| `ecs-processor` | `be.imgn.ecs.processor` | The annotation processor: components' storage, systems' loops   |
| `ecs-testing`   | `be.imgn.ecs.testing`   | `TestEngine`, a small real engine for one test                  |

## Using ecs

Depend on `ecs`, and run both annotation processors: `ecs-processor` generates the components' storage and the
systems' loops, and `inject-processor` the wiring.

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

A component is an interface of accessor pairs; a system is a method of a class, run once per entity that has its
components:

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
public class Movement {
    @Update
    void move(Position position, @Read Velocity velocity, @Delta float delta) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }
}
```

The injector builds the `Engine`, with every system compiled in the application, and its `World`:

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
}
```

Both processors claim no annotation, so a build compiling with `-Xlint:all -Werror` needs `-Xlint:all,-processing`.
On the module path, require `be.imgn.ecs` transitively and declare the generated factories in `module-info.java`, by
hand or with `inject-maven-plugin`. The [guide](https://imgn.dev/ecs/) has one page per feature.

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
