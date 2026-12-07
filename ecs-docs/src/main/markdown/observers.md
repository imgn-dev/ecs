# Observers

Some rules belong to the moment a component appears or disappears, not to every tick: scaling an enemy's health when
it spawns, leaving a corpse when a unit loses its health, counting the dead. An observer is a method that runs for
the entities that gained or lost a component, or were created or destroyed, in batches, after the change is applied.

An observer is declared on a host, beside its systems, with [`@OnAdd`](api:be.imgn.ecs.OnAdd),
[`@OnRemove`](api:be.imgn.ecs.OnRemove), [`@OnCreate`](api:be.imgn.ecs.OnCreate) or
[`@OnDestroy`](api:be.imgn.ecs.OnDestroy). It takes the parameters of a system except `@Delta`, and its component
parameters and aspect annotations filter the entities. It is not a system: it has no group, no handle and no
interval, and it is always active. A method name is unique among a host's systems and observers alike.

## Adds and removes

`@OnAdd` runs for the entities that gained a component, `@OnRemove` for those that lost it, by a removal or by their
destruction. The observed component is the first component parameter, or the one the annotation names, required when
it is a tag or not a parameter:

```java
@OnAdd
@With(Enemy.class)
void scale(Health health) {
    health.points(health.points() * 2);
}

@OnRemove
void lost(@Read Health health, @EntityId long entity, World world, Commands commands, Store<Corpse> corpses) {
    if (world.isAlive(entity)) {
        corpses.add(commands, entity);
    }
}
```

An add observer sees the current values and writes back those it does not read with `@Read`: `scale` doubles the
health of every enemy that gains it. A remove observer sees the values as they were just before the removal, captured
by the engine, so every component parameter is `@Read`; the entity's handle is dead when it was destroyed, and
`world.isAlive` tells a removal from a destruction.

Only a real change is an event: adding a component the entity already holds overwrites it, and writing a value is
not an event either. A component added then removed in the same round raises only the removal.

## Creations and destructions

`@OnCreate` runs for the entities created, `@OnDestroy` for those destroyed:

```java
@Singleton
public class Census {
    private int born;
    private int fallen;

    @OnCreate
    void born(@Read Health health) {
        born++;
    }

    @OnDestroy
    void fallen(@Read Health health) {
        if (health.points() <= 0) {
            fallen++;
        }
    }

    int births() {
        return born;
    }

    int deaths() {
        return fallen;
    }
}
```

An observer host is a bean like any system host. `Census` is a `@Singleton`, so the instance the engine runs is the
one the injector returns, and its counts are read from there:

```java
var census = injector.getInstance(Census.class);
assertThat(census.births()).isEqualTo(2);
assertThat(census.deaths()).isOne();
```

A creation observer sees the entity as the round left it, so its filters match the components added in that round:
those a buffer adds after `commands.create()`. A `world.create()` between ticks is a round of its own, which leaves
the entity without components: `born` never runs for it. A destruction observer sees the values just before the
destruction, after the `@OnRemove` observers of each of the entity's components ran.

## Rounds and order

Changes are applied in rounds: one buffer of a flush during a tick, or one structural `World` or `Store` call between
ticks. After each round, its observers run once per event, never once per entity: each receives every entity of the
round it matches. Removals come first, then destructions, creations and additions; the observers of one event run in
their host's binary name, then declaration order.

Between ticks, the observers of a call run before it returns: after `world.add(enemy, health)`, the health is already
doubled. During a tick, they run at the flush that applies the change, with the structure frozen as for any system.

## Recording changes

An observer records structural changes on its own [`Commands`](api:be.imgn.ecs.Commands), as `lost` adds a corpse.
They are applied as further rounds of the same flush or call, whose observers run in turn, pass after pass until no
observer records anything. A cascade that never settles stops after 1,000 passes with `IllegalStateException`.

While an observer runs, the calls that would change the world under the batch throw `IllegalStateException`:
structural `World` and `Store` calls, `world.commands()`, `world.query`, `world.store`, `world.trim()`, ticks, and a
handle's `activate` and `deactivate`. An observer that throws stops the flush or the call: what was applied before
stays applied, the rest is discarded, and the throwable propagates.

## What observers cost

Components no observer watches cost a branch per structural change. For an observed component, the engine records
each event in a batch reused from round to round, and a removal copies the removed values into a side table before
the row goes; observing removals also applies the structural changes of a buffer one at a time where they would
otherwise be coalesced into one row move. A steady state of observed events allocates nothing.
