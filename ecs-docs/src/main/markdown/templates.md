# Templates

Games create many entities of the same kind: goblins in a wave, bullets, particles. Building each one component by
component moves its row once per component added. A template holds the component values of a kind once, built at
setup, and each spawn creates the entity straight in its final table, with one cell copy per column.

## Building a template

[`world.template()`](api:be.imgn.ecs.World) returns a [`Template.Builder`](api:be.imgn.ecs.Template); `with` adds a
component value and `tag` a tag, and `build()` returns the immutable [`Template`](api:be.imgn.ecs.Template):

```java
var health = world.newValue(Health.class);
health.points(30);
goblin = world.template()
        .with(world.newValue(Position.class))
        .with(health)
        .tag(Enemy.class)
        .build();
```

`with` copies the value when it is called, so the host can reuse `health` afterwards; adding a component a second
time replaces it, and a data component passed to `tag` throws `IllegalArgumentException`. Building a template
allocates and is refused during a tick; spawning one does not allocate. Build templates at setup, in a host's
constructor or a singleton's, and keep them: a template belongs to the world that built it, and another world
refuses it with `IllegalArgumentException`.

## Deriving a template

`derive()` starts a builder from an existing template, to make a variant without repeating its components:

```java
archer = goblin.derive().with(new Bow()).build();
```

The base template is unchanged. An archer is a goblin with a bow, spawned in its own table.

## Spawning

A system spawns through its buffer, as it creates: [`commands.spawn(template)`](api:be.imgn.ecs.Commands) returns a
provisional handle, and the entity appears at the flush. Between ticks,
[`world.spawn(template)`](api:be.imgn.ecs.World) creates it at once:

```java
long archer = world.spawn(enemies.archer());
```

A spawn is a creation followed by the template's additions: observers see one `@OnCreate`, then one `@OnAdd` per
component, in one round, and `@Added` systems see each component once. The checks are those of `create`: during a
tick, `world.spawn` throws `IllegalStateException`, and so does `commands.spawn` on a buffer that is not recording.

## Per-spawn values

Values that differ per entity, such as a position, are added after the spawn, on the same handle:

```java
@Wave
void spawn(Commands commands, Store<Position> positions) {
    for (int i = 0; i < 10; i++) {
        long goblin = commands.spawn(enemies.goblin());
        at.x(i * 2);
        positions.add(commands, goblin, at);
    }
    commands.spawn(enemies.archer());
}
```

The template already holds a `Position`, so the add overwrites it. In a buffer, a spawn and the adds and removes that
follow it on its handle are applied together: the entity is created in the table it ends up in, the template's cells
are copied, then the run's values overwrite them, with no row moved. The result is that of applying the operations
one by one, events and change stamps included. An add of a component the template lacks costs the usual move.

## Templates and relationships

A template may hold a relationship, such as a `ChildOf` naming a parent: every spawn is then linked under that
target. `build()` checks the target is alive. If the target dies later, a spawn applies the relationship's policy as
if the target had just been destroyed: `REMOVE` spawns the entity without the relationship, `DESTROY_SOURCE` destroys
it once spawned, and `NONE` stores it unlinked; between ticks, `world.spawn` throws `IllegalArgumentException`
instead. A template can be written to a stream and read into another world, as [snapshots](serialization.md) describe.
