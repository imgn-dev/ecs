# Structural changes

## Commands

Creating and destroying entities, and adding and removing components, change the world's structure: they move rows
between tables. A system iterating a table must not see it change under it, so while a group ticks, the structure is
frozen and a system *records* its changes on its [`Commands`](api:be.imgn.ecs.Commands) parameter:

```java
public class Deaths {
    @Combat
    void die(@Read Health health, @EntityId long entity, Commands commands) {
        if (health.points() <= 0) {
            commands.destroy(entity);
        }
    }
}
```

Each system has a buffer of its own. When the group's tick ends, the buffers are applied one after the other, in the
group's [defined order](scheduling.md#the-defined-order), each in the order it recorded. A system does not see the
changes of the systems before it in the same tick, unless a [flush point](#flush-points) stands between them.

A buffer records only while its system runs. Kept by the host and used later, or by another system, it throws
`IllegalStateException` before recording anything, so a change can never land in the wrong tick.

## Stores

Components are added and removed through a [`Store`](api:be.imgn.ecs.Store) parameter, the component's typed access,
which records on the system's buffer:

```java
public class Wrecks {
    private final Position at;

    @Inject
    public Wrecks(World world) {
        at = world.newValue(Position.class);
    }

    @Combat
    @Flush
    void leave(
            @Read Health health,
            @Read Position position,
            Commands commands,
            Store<Position> positions,
            Store<Wreck> wrecks) {
        if (health.points() <= 0) {
            long wreck = commands.create();
            at.x(position.x());
            at.y(position.y());
            positions.add(commands, wreck, at);
            wrecks.add(commands, wreck);
        }
    }
}
```

`positions.add(commands, wreck, at)` copies the value when it records, so the host reuses `at`, made once with
`world.newValue` in its constructor, for every wreck; `wrecks.add(commands, wreck)` adds a tag. A store also reads and
writes any entity's component at once, through `read(entity, into)` and `write(entity, from)`: that is how a system
reaches the components of other entities than the one it runs for. A `@Read Store<C>` only reads.

A system's stores belong to it: their writes are legal only while it runs. Code between ticks uses
[`world.store(Class)`](world.md#reading-and-writing-values) instead.

## Provisional handles

`commands.create()` returns a *provisional* handle: the entity does not exist yet, so the handle is a placeholder,
with bit 63 set. It is good for one thing, recording more changes on the same buffer, as `leave` does with `wreck`.
When the buffer is applied, the entity is created and every change recorded on its provisional handle goes to it.

The world rejects a provisional handle: `world.isAlive`, `world.add`, a store's `read` and every other call that takes
an entity throw `IllegalArgumentException` for it. Applying a buffer that names a provisional handle of a buffer not
applied yet throws `IllegalStateException`; within one tick, buffers apply in the group's order, so a handle passed
to a later system is fine.

## Flush points

[`@Flush`](api:be.imgn.ecs.Flush) applies every change recorded so far in the tick, by every system of the group, right
after its system runs. `leave` above is a flush point: once it ran, the dead ships are gone and their wrecks exist,
with their components, so a later system of the same tick matches them:

```java
@Combat
@After(Wrecks.class)
@With(Wreck.class)
void collect(@Read Position position) {
    found++;
}
```

The flush point belongs to the group's schedule, not to the system's run: it applies on every tick, even one where an
interval system does not fire or the system is deactivated.

## The frozen structure

During a tick, the world's structural calls throw `IllegalStateException`. Between ticks, an open cursor freezes the
structure too, so a loop over a query never sees its tables change; changes made in the loop go through the world's
own buffer, [`world.commands()`](api:be.imgn.ecs.World), and are applied when the last open cursor closes:

```java
var wrecks = world.query(Aspect.with(Wreck.class));
try (var cursor = wrecks.cursor()) {
    while (cursor.next()) {
        world.commands().destroy(cursor.entity());
    }
}
```

A frozen structure does not freeze values: between ticks, under a cursor, `world.store` still reads and writes them.
During a tick, values go through the systems' own parameters and stores; a store from `world.store` throws there.

## When a system fails

If a system throws, its group's tick stops. The systems after it do not run, and every change recorded since the last
flush point is discarded, so the world never holds half of a tick's structural changes; the provisional handles of
those changes become stale. The exception propagates unchanged from `tick`, and the next tick runs normally.

What already happened stays: component values the systems wrote, and what an earlier flush point applied. A flush
that throws stops the tick the same way, keeping what it applied before the failing change.
