# Aspects and queries

## Aspects

A system's *aspect* is the set of entities it runs on. Its component parameters give the components the entities must
have; annotations on the method refine it without adding parameters:

- [`@With`](api:be.imgn.ecs.With) requires components the system does not take, such as tags;
- [`@Without`](api:be.imgn.ecs.Without) excludes the entities that have any of the components;
- [`@WithAny`](api:be.imgn.ecs.WithAny) requires at least one of the components.

```java
public class Weather {
    @Climate
    @Without(Frozen.class)
    void warm(Temperature temperature) {
        temperature.degrees(temperature.degrees() + 1);
    }
}
```

`warm` runs on every entity with a `Temperature` and without the `Frozen` tag. Matching is decided once per table,
when the table is created, never per entity: an aspect costs nothing while the group ticks.

An aspect used in several places becomes an annotation of its own, marked
[`@AspectAnnotation`](api:be.imgn.ecs.AspectAnnotation):

```java
@AspectAnnotation(
        withAny = {Enemy.class, Boss.class},
        without = Frozen.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface ActiveFoe {}
```

```java
@Climate
@ActiveFoe
void raise(@Read Position position) {
    raised++;
}
```

A component both required and excluded makes the aspect impossible, which fails to compile.

## Optional components

A component parameter marked `@Nullable` (from JSpecify) is optional: the system runs on the entities that have the
other components, and receives `null` where this one is missing.

```java
public class Cooling {
    @Climate
    void cool(Temperature temperature, @Nullable Insulation insulation) {
        float loss = insulation == null ? 2 : 2 * insulation.factor();
        temperature.degrees(temperature.degrees() - loss);
    }
}
```

Whether a table holds the component is decided once per table, so the generated loop tests no presence per entity.

## Queries

A system runs over its own aspect. To look at *other* entities, such as the fires near each body, it takes a
[`Query`](api:be.imgn.ecs.Query): a live view of the entities matching another aspect, which counts them, tests one,
and iterates them with a [`Cursor`](api:be.imgn.ecs.Cursor). Values are read, and written, through stores.

### Query parameters

A `Query` parameter carries its aspect as annotations, `@With` and the rest, or an aspect annotation:

```java
@Heat
void heat(
        Temperature temperature,
        @Read Position position,
        @With(Burning.class) Query fires,
        @Read Store<Position> positions) {
    for (var cursor = fires.cursor(); cursor.next(); ) {
        positions.read(cursor, fire);
        if (Math.abs(fire.x() - position.x()) <= 1 && Math.abs(fire.y() - position.y()) <= 1) {
            temperature.degrees(temperature.degrees() + 5);
        }
    }
}
```

`positions.read(cursor, fire)` copies the values at the cursor's row into `fire`, a value the host made once. A query
parameter is usable only while its system runs, and so are its cursors: the generated code takes every cursor back
after each call, so a `break` out of the loop leaks nothing.

A query costs a cursor step and a store read per entity: it is the tool for cross-entity lookups, not for bulk work.
A loop that touches every entity of a set belongs in a system of its own.

### Queries outside systems

Code between ticks builds its queries with [`world.query`](api:be.imgn.ecs.World), from an
[`Aspect`](api:be.imgn.ecs.Aspect), once, at setup:

```java
var frozen = world.query(Aspect.with(Frozen.class, Temperature.class));
var temperature = world.newValue(Temperature.class);
var temperatures = world.store(Temperature.class);
```

```java
try (var cursor = frozen.cursor()) {
    while (cursor.next()) {
        temperatures.read(cursor, temperature);
        total += temperature.degrees();
    }
}
```

`contains(entity)` takes constant time; `count()` adds up the sizes of the matching tables, one step per table, and
with change filters tests each row:

```java
int count = frozen.count();
boolean held = frozen.contains(frozenBody);
```

`Aspect.with(...)` takes `.without(...)` and `.withAny(...)` too. A world query is for code between ticks; during a
tick, systems use query parameters.

### Cursors

`cursor()` hands out a cursor from a small pool the query owns, so iterating allocates nothing. Nested loops over the
same query take one cursor each, up to the pool's depth, four by default:

```java
var injector = Injector.builder()
        .bind(EngineConfig.class, EngineConfig.defaults().cursorPoolDepth(8))
        .build();
```

A cursor returns to its pool when `next()` returns `false`, or when it is closed: a loop between ticks that may stop
early closes its cursor with try-with-resources. `newCursor()` creates a dedicated cursor instead, for code that keeps
one.

While a cursor opened between ticks is open, the world's structure is frozen, as during a tick: changes go through
`world.commands()` and apply when the last cursor closes
([The frozen structure](structural-changes.md#the-frozen-structure)).
