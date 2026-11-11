# Milestone 10: Templates

## Scope

- **Template builder** (vision §7.12, [templates](../decisions/templates.md)): `world.template()` returns a
  `Template.Builder`; `with(value)` copies a data component's fields in (references shallowly, through its
  descriptor, looked up by class: setup-time), `tag(Class)` adds a tag, `build()` returns an immutable `Template`.
  Adding a component twice keeps the last value. `with` given a tag instance throws `IllegalArgumentException`
  pointing to `tag`; a class that is not a component throws too. Like `world.store`, `world.template()` throws during
  a tick (§7.5); building happens between ticks, including in a host's `@Inject` constructor before engine build.
- **One-row tables** (§7.12, §6 *Matching*): a template stores its values in a private one-row table of its target
  archetype, without stamp columns, which systems and queries never match. `build()` resolves the target table (the
  world's real table for that component set, created then if missing and matched like any new table) and caches it
  in the template; `World.trim()` never drops it.
- **`derive()`** (§7.12): `template.derive()` returns a builder holding a copy of the template's values; `with` and
  `tag` add or replace components, and `build()` makes a new, independent template. The base is unchanged. Removing a
  component in a derived template is not provided: build another template.
- **Spawning** (§7.12, §7.3): `world.spawn(template)` between ticks and `commands.spawn(template)` during a tick (or
  into `world.commands()` while a cursor is open). A spawn creates the entity and inserts one row into the cached
  target table with one `System.arraycopy` per column from the template's row: no transition lookup, no allocation,
  no per-type code. `commands.spawn` records the operation with the template in a preallocated operand column and
  returns a provisional handle (Milestone 2), resolved at the flush in buffer order like `commands.create()`.
  Spawning a template built by another world throws `IllegalArgumentException` (one reference comparison).
- **Per-spawn values** (§7.12 *Per-spawn values*): adding a component the spawned entity already has overwrites it in
  place (Milestone 2), so a parameterized recipe is a plain method of an injected class taking the caller's
  `Commands` and stores; nothing new is needed beyond spawning, and this milestone tests and benchmarks the pattern.
- **Spawns and the other features**:
  - change detection (§7.7): the inserted row's stamp columns get `added` and `changed` set to the current counter
    for every tracked component, and the table's latest stamps are raised;
  - observers (§7.8): a spawn is a create followed by one add per component, in that round: `@OnCreate`, then the
    `@OnAdd` observers of each of its components; a per-spawn overwrite in the same round fires nothing more, and add
    observers, dispatched after the round, see the overwritten values;
  - relationships (§7.10): each relationship component of the template links the new entity into its target's list;
    a dead target follows the Milestone 9 rule (`IllegalArgumentException` from `world.spawn`, the policy at a flush).
    Template values cannot hold provisional handles: `with` rejects one in an `@EntityRef` field.
- `TemplateBenchmark`; the exact zero-allocation test extended.

## Non-goals

- Serializing templates: Milestone 12.
- Per-worker spawn buffers of `@Parallel` systems: Milestone 11 (the operation is recorded like any other).
- Lambda-based entity factories: not provided (§7.12). Mutating a built template, or a live link between a derived
  template and its base: not provided.

## Modules

- `ecs`: `Template`, `Template.Builder`, `world.template()`, `world.spawn`, `commands.spawn`; template tables, target
  caching and row insertion in the world's storage; the spawn operation in command buffers and the flush.
- `ecs-processor`: nothing new (templates use the descriptors' columns and copy statics of Milestone 1).
- `ecs-tests`: end-to-end template tests; the exact zero-allocation test extended.
- `ecs-benchmarks`: `TemplateBenchmark`.
- `ecs-testing`: unchanged. No POM changes.

## API sketch

```java
package be.imgn.ecs;

public final class Template {                      // immutable; no public constructor
    public Builder derive();

    public interface Builder {
        Builder with(Object component);            // copies the fields in; replaces a value already present
        Builder tag(Class<?> tag);
        Template build();
    }
}

public interface World {                           // extended
    Template.Builder template();                   // throws IllegalStateException during a tick
    long spawn(Template template);                 // between ticks; throws while a cursor is open
}

public interface Commands {                        // extended
    long spawn(Template template);                 // a provisional handle, resolved at the flush
}
```

## Usage examples

Building templates at setup, one derived from another:

```java
var health = new Health();
health.points = 30;
var goblin = world.template()
        .with(new Position())             // a default, overwritten per spawn
        .with(new Velocity())
        .with(health)
        .tag(Enemy.class)
        .build();
var archer = goblin.derive().with(new Bow(5)).build();

long entity = world.spawn(archer);        // between ticks: one row insertion, observers run before return
```

A parameterized recipe used by a system (the vision's §7.12 example):

```java
public final class Enemies {
    private final Template goblin;
    private final Position position = new Position();   // reused for every spawn

    @Inject
    public Enemies(World world) {
        var health = new Health();
        health.points = 30;
        goblin = world.template().with(new Position()).with(health).tag(Enemy.class).build();
    }

    /** Spawns a goblin at (x, y). */
    public long goblin(Commands commands, Store<Position> positions, float x, float y) {
        long entity = commands.spawn(goblin);
        position.x = x;
        position.y = y;
        positions.add(commands, entity, position);      // already has a Position: overwritten in place
        return entity;
    }
}

public final class Waves {
    private final Enemies enemies;

    @Inject
    public Waves(Enemies enemies) {
        this.enemies = enemies;
    }

    @Update
    @Interval(5f)
    void spawnWave(Commands commands, Store<Position> positions) {
        for (int i = 0; i < 10; i++) {
            enemies.goblin(commands, positions, i * 2f, 0f);
        }
    }
}
```

A template holding a relationship, spawned under a parent:

```java
var childOf = new ChildOf();
childOf.parent = ship;                     // a live entity
var turret = world.template().with(childOf).with(new Turret()).build();
world.spawn(turret);                       // linked under ship; destroyed with it (DESTROY_SOURCE)
```

## Dependencies

- Milestone 1: tables, column copies, descriptors, entity records, `World`.
- Milestone 2: `Commands`, provisional handles, the flush, the overwrite rule, tags, typed stores, `world.commands()`,
  `World.trim()`.
- Milestone 3: matching of new tables, and template tables excluded from it; cursors freezing the structure.
- Milestone 4: interval systems (the example).
- Milestone 7: stamps of inserted rows and latest stamps.
- Milestone 8: create and add events for spawns.
- Milestone 9: relationship components linked on spawn; provisional handles rejected in `@EntityRef` values.

## Prerequisites from gaia and inject

Nothing from gaia or inject beyond what Milestone 1 uses (inject 0.1.1 injecting `World` into hosts' constructors).
Missing: none.

## Test requirements

Runtime unit tests (`ecs`): the one-row table holds exactly the built values (references shared, not copied); the
target table is created at `build()` when missing, cached, and survives `World.trim()`; template tables match no
system or query, including systems built after the template; `derive()` leaves the base unchanged and replaces or
adds values; last value wins in a builder; argument checks (tag through `with`, non-component class, provisional
handle in an `@EntityRef` field, template of another world).

End-to-end tests (`ecs-tests`):

- `world.spawn` and `commands.spawn` give entities with exactly the template's components and values; spawns in one
  buffer resolve to real handles in buffer order, mixed with `commands.create()`; spawning during a tick through
  `World` throws; `world.spawn` while a cursor is open throws and `world.commands().spawn` is applied at the last
  close;
- per-spawn values: the recipe pattern from a system and between ticks; the overwrite does not move the entity;
- `@Added`/`@Changed` systems see spawned entities once; `@OnCreate` then `@OnAdd` per component fire with the
  overwritten values; relationship components in templates link and follow their policy;
- templates built in a host's `@Inject` constructor before engine build, then spawned from systems.

## Acceptance criteria

### Functional

- `./mvnw verify` passes with all the tests above; earlier milestones' tests still pass.

### Performance

`TemplateBenchmark` in `ecs-benchmarks`. Steady population of 100k entities; each tick a system destroys the 1 %
oldest and spawns 1k from a template of four data components (`Position`, `Velocity`, `Health`, `Sprite` with a
reference field) and two tags, with a per-spawn `Position`. The flyweight-structured baseline inserts the same rows by
hand (one `System.arraycopy` per column from a one-row source, entity records updated) and writes the per-spawn value
through a flyweight; the idiomatic baseline writes the columns directly.

- `spawnCommands`: spawning through `commands.spawn` and the recipe: ≥ 0.80 of the flyweight baseline.
- `spawnWorld`: the same between ticks with `world.spawn` and a store from `world.store`: ≥ 0.80.
- `spawnVersusAdds`: the same entities built with `commands.create()` and six adds: `spawnCommands` is at least
  2 times faster.
- `spawnObservedTracked`: `spawnCommands` with an `@OnAdd(Health)` observer and `Position` tracked: reported.

The ratio to the idiomatic baseline is reported for each case. `gc.alloc.rate.norm` < 0.01 B/op per tick in steady
state for every case. The exact zero-allocation test in `ecs-tests` is extended with `commands.spawn` and
`world.spawn` with per-spawn values, tracked components, observers and a relationship component, and still measures
zero bytes over N ticks. Building a template is setup and may allocate (§8.6): no criterion applies to it, beyond
the first spawn needing no transition lookup.
