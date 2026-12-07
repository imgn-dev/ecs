# The world

## The world and the engine

The [`World`](api:be.imgn.ecs.World) holds the entities and their components; the
[`Engine`](api:be.imgn.ecs.Engine) holds the systems and runs them over the world. Both are inject singletons, built
by the injector from every component and system compiled in the application:

```java
var engine = injector.getInstance(Engine.class);
var world = engine.world();
```

Any class the injector builds can take the `World` as a constructor parameter, as a host does to make its values at
setup. A class the systems depend on takes `Provider<Engine>` rather than the engine, which is built from those
systems. A no-entity system that needs the world takes it as a parameter.

## Entities and handles

An entity is a `long` handle; it has no class and no state of its own beyond its components.
[`world.create()`](api:be.imgn.ecs.World) returns a new entity without components, and `destroy` removes it with
everything it holds:

```java
long ship = world.create();
world.destroy(ship);
long next = world.create();
```

A handle holds an index and a generation. Destroying an entity frees its index for a later entity, with the next
generation, so `next` may sit where `ship` was while `ship` stays dead: a destroyed entity's handle is never alive
again, and `world.isAlive(ship)` stays `false`. A handle is never `0L`, which makes `0L` a safe "no entity".

## Adding and removing components

`add` copies a component value into the entity's row; `add` with a class adds the component's default value, or a
tag; `remove` takes a component away:

```java
var position = world.newValue(Position.class);
position.x(10);
world.add(ship, position);
world.add(ship, Docked.class);
world.remove(ship, Docked.class);
```

The value is any instance of the component type: a value from `newValue`, an instance of a component class, or your
own implementation of a component interface. The world copies its members and keeps nothing, so the same value can be
reused for the next entity. Adding a component the entity already has overwrites it in place; removing one it does
not have does nothing.

Each `add` or `remove` moves the entity to the table of its new set of components. The world caches those
transitions, so after the first time a move costs a lookup and one copy per column.

## Reading and writing values

Between ticks, a typed [`Store`](api:be.imgn.ecs.Store) reads and writes an entity's component without class
lookups. Obtain it once, at setup, and reuse it:

```java
Store<Position> positions = world.store(Position.class);
positions.read(ship, position);
position.x(position.x() + 1);
positions.write(ship, position);
```

`read` copies the entity's values into the given instance, and `write` copies them back; neither allocates. A store
also adds and removes its component, like the world.

## Between ticks

Everything on this page happens between ticks, on the thread that ticks the engine. While a group ticks, the world's
structure is frozen: `create`, `destroy`, `add`, `remove` and `store` throw `IllegalStateException`, so a system that
calls them fails its tick. A system records its structural changes on its
[`Commands`](structural-changes.md#commands) instead, and they are applied once it is safe.

A cursor opened between ticks freezes the structure too, until it closes; changes made meanwhile go through
`world.commands()` ([The frozen structure](structural-changes.md#the-frozen-structure)).
