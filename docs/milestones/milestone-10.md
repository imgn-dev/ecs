# Milestone 10: Templates

## Scope

- **Template builder** (vision §7.12, [templates](../decisions/templates.md)): `world.template()` returns a
  `Template.Builder`; `with(value)` copies a data component's stored members in (fields and accessor columns, read
  through the component's own members by its descriptor's `copyIn`, references shallowly; the component is resolved
  from the value's class as `world.add` resolves it: setup-time), `tag(Class)` adds a tag, `build()` returns an
  immutable `Template`. Adding a component twice keeps the last value. `with` given a tag instance adds that tag, as
  `world.add(entity, value)` does (Milestone 2); `tag` given a data component class throws `IllegalArgumentException`
  pointing to `with` (a default of any shape is spelled `with(world.newValue(C.class))`, a detached `$C$$Impl`
  holding the defaults), so a relationship can only be added with a value, never by class (it has no default
  target); a class or value that is not a component throws `IllegalArgumentException`. An empty template
  (`world.template().build()`) is legal: spawning it is a create. Like
  `world.store`, `world.template()` throws `IllegalStateException` during a tick (§7.5) and when called from an
  observer; so do `template.derive()` and `build()`, which a system or observer could otherwise reach through a
  template or a builder kept from setup: building may create and match a table (below), which would append to match
  arrays during iteration, break the frozen structure of §7.3, and allocate inside `tick` (§8.1). Each check is one
  read of the world's tick and observer-depth state, off the hot path. Building therefore happens between ticks,
  including in a host's `@Inject` constructor before engine build.
- **One-row tables** (§7.12, §6 *Matching*): a template stores its values in a private one-row table of its target
  archetype, without stamp columns. Template tables are kept apart from the world's table list, so every enumeration
  of the world's tables skips them: matching for systems and queries, stamp-column allocation when a later query
  starts tracking a component (Milestone 7), `World.trim()`, snapshots (Milestone 12) and the assertions of
  Milestone 13. The template row's entity column holds `0L` and is never copied: a spawn writes the new handle.
  `build()` resolves the target table (the world's real table for that component set, created then if missing and
  matched like any new table) and caches it in the template; `World.trim()` never drops it. Since it may create and
  match a table, `build()` also throws `IllegalStateException` while a query cursor opened between ticks is open (the
  structure is frozen, Milestone 3), as `world.spawn` does.
- **`derive()`** (§7.12): `template.derive()` returns a builder holding a copy of the template's values; `with` and
  `tag` add or replace components, and `build()` makes a new, independent template. The base is unchanged. Removing a
  component in a derived template is not provided: build another template.
- **Spawning** (§7.12, §7.3): `world.spawn(template)` between ticks and `commands.spawn(template)` during a tick (or
  into `world.commands()` while a cursor is open). A spawn creates the entity and inserts one row into the cached
  target table with one cell copy per column from the template's row (Milestone 1's per-kind copy, as `Table.moveRow`
  does, over two tables of the same layout): no transition lookup, no allocation, no per-type code. `world.spawn` is
  structural: it throws `IllegalStateException` during a tick, while a cursor is open and when called from an
  observer (Milestone 8's rule). `commands.spawn` checks the buffer's `recording` flag first, like every recording
  call (Milestone 2: `IllegalStateException` unless the buffer's owner runs), then records the operation with the
  template in a side array indexed by the operation's slot (Milestone 5's pattern for activations, grown by doubling
  and kept) and returns a provisional handle (Milestone 2), resolved at the flush in buffer order like
  `commands.create()` (a create for Milestone 2's resolution rule). Spawning a template built by another world throws
  `IllegalArgumentException` (one reference comparison).
- **Per-spawn values** (§7.12 *Per-spawn values*): adding a component the spawned entity already has overwrites it in
  place (Milestone 2), so a parameterized recipe is a plain method of an injected class taking the caller's
  `Commands` and stores. A spawn and the operations that follow it on its handle are applied together, so the
  overwrite costs no row move; this milestone tests and benchmarks the pattern.
  A relationship whose target varies per spawn stays out of the template and is added per spawn: a template's
  relationship target is fixed when the template is built. In a buffer, a spawn and the adds and removes that follow
  it on its provisional handle form one run, as a create and its run do (Milestone 2): the entity is inserted straight
  into the table the run ends in, the template's cells copied there, then the run's added values in record order, so
  the per-spawn overwrite and a per-spawn relationship cost no row move. The result is that of applying them one by
  one.
- **Spawns and change detection** (§7.7): the inserted row's stamp columns get `added` and `changed` (tags: `added`
  only, Milestone 7) set to the current counter for every tracked component, and the table's latest stamps are raised. A
  per-spawn overwrite stamps `changed` again (Milestone 7's overwrite rule).
- **Spawns and observers** (§7.8): a spawn is a create followed by one add per component of the template, in the
  round that applies it: `@OnCreate`, then the `@OnAdd` observers of each component. An overwrite of a present
  component is not an add event (Milestone 8), so the two spawning paths differ for observers:
  - *during a tick* (`commands.spawn`, or `world.commands()` at the last cursor close): the spawn and the recipe's
    adds are in one buffer, so one round; add observers are dispatched after it and see the overwritten values;
  - *between ticks* (`world.spawn`): the spawn is its own round, so `@OnCreate` and `@OnAdd` run with the template's
    values before `world.spawn` returns; the recipe's immediate `positions.add` then overwrites in place, stamps
    `changed` and fires no event. Code whose add observers must see per-spawn values between ticks records the spawn
    and its adds into `world.commands()` under an open cursor, or runs in a system.
- **Entity references in template values** (§7.3 *Provisional handles*, Milestone 9): `with` applies Milestone 9's
  rule for values outside buffers to every `@EntityRef` member of the value (a field or an accessor pair),
  relationship or not: a provisional handle throws `IllegalArgumentException`. The check reads the copied row's
  reference columns, as Milestone 9's immediate adds do, so a user getter is read once. Template rows are in no flush,
  so a provisional handle copied in would never be remapped and would reach every spawned row. A plain `@EntityRef`
  member may hold a dead handle or `0L`, as in `world.add`.
- **Spawns and relationships** (§7.10, Milestone 9): each relationship component of the template links the new entity
  into its target's list. `with` also rejects a relationship value whose target is not alive at that moment (`0L`
  included) with `IllegalArgumentException`, since a dead target can never become alive again. The target may die
  after `build()`, so each spawn checks it again (one generation compare per relationship component of the template):
  - `world.spawn` with a dead target throws `IllegalArgumentException` before any change: no entity, no event;
  - at a flush, Milestone 9's rule for an add with a dead target applies to the spawned row, in the same round: `REMOVE`
    drops the relationship (the row is inserted straight into the table without it, reached through the ordinary
    transition from the target table, created and cached the first time like any transition; no event and no stamp
    for the relationship, events and stamps for the other components as above); `DESTROY_SOURCE` destroys the spawned
    entity (its provisional handle resolves to the now dead handle; as for an add followed by a destroy in one round,
    Milestone 8 fires only `@OnRemove` per component, then `@OnDestroy`, with the template's values, and later
    operations on the entity in the buffer, such as the recipe's add, are skipped); `NONE` stores the value unlinked,
    with the usual events and stamps.
- `TemplateBenchmark`; the exact zero-allocation test extended.

## Non-goals

- Serializing templates: Milestone 12.
- Per-worker spawn buffers of `@Parallel` systems: Milestone 11 (the operation is recorded like any other).
- Lambda-based entity factories: not provided (§7.12). Mutating a built template, or a live link between a derived
  template and its base: not provided.
- Relationship targets that vary per spawn inside a template: not provided (add the relationship per spawn).

## Modules

- `ecs`: `Template`, `Template.Builder`, `world.template()`, `world.spawn`, `commands.spawn`; template tables kept
  apart from the world's table list, target caching and row insertion in the world's storage; the spawn operation in
  command buffers and the flush, with the relationship check per spawn.
- `ecs-processor`: nothing new (templates use the descriptors' columns and their `copyIn`, Milestone 1).
- `ecs-tests`: end-to-end template tests; the exact zero-allocation test extended.
- `ecs-benchmarks`: `TemplateBenchmark`.
- `ecs-testing`: unchanged. No POM changes.

## API sketch

```java
package be.imgn.ecs;

public final class Template {                      // immutable; no public constructor
    public Builder derive();                       // ISE during a tick or from an observer

    public interface Builder {
        Builder with(Object component);            // copies the stored members in; replaces a value already present;
                                                   // a tag instance adds the tag; IAE: not a component, a
                                                   // provisional handle in any @EntityRef member, or a
                                                   // relationship whose target is not alive
        Builder tag(Class<?> tag);                 // IAE: a data component (use with) or not a component
        Template build();                          // ISE during a tick, from an observer, or while a cursor
                                                   // opened between ticks is open
    }
}

public interface World {                           // Milestones 1 to 9, plus:
    Template.Builder template();                   // ISE during a tick or from an observer
    long spawn(Template template);                 // ISE during a tick, while a cursor is open, or from an observer;
                                                   // IAE: another world's template, or a relationship target dead
}

public final class Commands {                      // Milestones 2 and 5, plus:
    public long spawn(Template template);          // a provisional handle, resolved at the flush; ISE unless
                                                   // the buffer's owner runs; IAE: another world's template
}
```

### As built

Where the code differs from the sketch above ([plan](../plans/milestone-10.md), its runtime notes):

- `World.template()` returns a `Template.Builder`; `Table.copyRow` is the spawn's only per-column work; there is no
  `Table.transitionCount()`.
- `build()` refuses a relationship target that is no longer alive, as `with` and snapshot reads do.
- Check orders: `template()`, `derive()`, `build()` check the observer guard, then the tick, and `build()` the open
  cursors; `Commands.spawn` checks recording, then `null`, then another world's template.
- `SPAWN` is operation code 1; a spawn and the operations that follow it on its handle are applied together, every
  component the entity ends with stamped as a fresh add.
- The end-to-end hosts live in `be.imgn.ecs.tests.templates`, in groups of their own.

## Usage examples

Building templates at setup, one derived from another. `Position` and `Velocity` are the vision's accessor
interfaces, `Health` a field class, `Enemy` an empty interface (a tag):

```java
@Component
public class Bow {
    public int damage;
}

var health = new Health();
health.points = 30;
var goblin = world.template()
        .with(world.newValue(Position.class))   // a default, overwritten per spawn
        .with(world.newValue(Velocity.class))
        .with(health)
        .tag(Enemy.class)
        .build();
var bow = new Bow();
bow.damage = 5;
var archer = goblin.derive().with(bow).build();

long entity = world.spawn(archer);              // between ticks: one row insertion, observers run before return
```

`$Bow$$Impl` extends `Bow` and calls its no-argument constructor, or else the only non-private one with zero-valued
arguments (§3.2); a plain `new Bow()` given to `with` is copied through the same descriptor.

A parameterized recipe used by a system (the vision's §7.12 example):

```java
public final class Enemies {
    private final Template goblin;
    private final Position position;                    // reused for every spawn

    @Inject
    public Enemies(World world) {
        var health = new Health();
        health.points = 30;
        goblin = world.template()
                .with(world.newValue(Position.class))
                .with(health)
                .tag(Enemy.class)
                .build();
        position = world.newValue(Position.class);
    }

    /// Spawns a goblin at (x, y).
    public long goblin(Commands commands, Store<Position> positions, float x, float y) {
        long entity = commands.spawn(goblin);
        position.x(x);
        position.y(y);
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

Relationships: a fixed target inside the template, or a per-spawn target added after the spawn:

```java
@Component public class Turret { public int ammo; }   // a data component
@Component public interface Hull {}                    // a tag

var childOf = new ChildOf();
childOf.parent = ship;                     // a live entity
var shipTurret = world.template().with(childOf).with(new Turret()).build();
world.spawn(shipTurret);                   // linked under ship; destroyed with it (DESTROY_SOURCE)

public final class Armory {
    private final Template turret;               // no ChildOf: the parent varies per spawn
    private final ChildOf mount = new ChildOf(); // reused for every spawn

    @Inject
    public Armory(World world) {
        turret = world.template().with(new Turret()).build();
    }

    @Update
    @Added(Hull.class)
    void arm(@EntityId long carrier, Commands commands, Store<ChildOf> parents) {
        long entity = commands.spawn(turret);
        mount.parent = carrier;
        parents.add(commands, entity, mount);    // applied with the spawn: no row move
    }
}
```

## Dependencies

- Milestone 1: tables, column copies, descriptors, entity records, `World`.
- Milestone 2: `Commands`, provisional handles, the flush, the overwrite rule, tags (instances included), typed stores,
  `World.trim()`, operations on dead entities skipped at a flush.
- Milestone 3: matching of new tables (this milestone keeps template tables out of it); cursors freezing the
  structure; `world.commands()` and its application at the last cursor close.
- Milestone 4: interval systems (the example).
- Milestone 5: the command buffer's 3-bit operation codes and side arrays indexed by an operation's slot (the
  activation operations), which the spawn operation follows.
- Milestone 7: stamps of inserted rows, latest stamps, the overwrite stamping `changed`, stamp columns allocated by
  later tracking (template tables are not enumerated).
- Milestone 8: rounds, create and add events, overwrites firing nothing, add-then-destroy in one round, the rule that
  structural calls from observers throw.
- Milestone 9: relationship components linked on spawn; the dead-target rule and policies; provisional handles
  rejected in `@EntityRef` values.

## Prerequisites from gaia and inject

Nothing from gaia or inject beyond what Milestone 1 uses (inject 0.2.0 injecting `World` into hosts' constructors).
Missing: none.

## Test requirements

Runtime unit tests (`ecs`):

- the one-row table holds exactly the built values (references shared, not copied) and `0L` in its entity column;
  the target table is created at `build()` when missing, cached, and survives `World.trim()`;
- template tables match no system or query, including systems and queries built after the template; a query that
  starts tracking a component after the template was built adds stamp columns to the target table, not to the
  template table, and spawns still stamp correctly;
- spawning templates whose relationship targets are alive (or that have none) leaves the world's transition caches
  and table count unchanged (no transition lookup); a `REMOVE` spawn with a dead target creates its transition once,
  and later such spawns leave the caches and table count unchanged;
- `derive()` leaves the base unchanged and replaces or adds values; last value wins in a builder; an empty template
  spawns an entity with no component;
- argument checks: a tag instance through `with` adds the tag; a data component (a relationship included) through
  `tag`, a non-component class or value, a provisional handle in a plain `@EntityRef` member (Milestone 9's `Owner`,
  and `Holder` for an accessor member) and in a relationship value, a dead target (`0L` included) in a relationship
  value, a template of another world all throw `IllegalArgumentException`, and a failed `with` leaves the builder
  unchanged; a dead handle or `0L` in a plain `@EntityRef` member is accepted;
- state checks, all throwing `IllegalStateException` and leaving the world's tables and match arrays unchanged:
  `world.template()` during a tick and from an observer; `template.derive()` in a system and in an observer;
  `build()` of a builder kept from setup, in a system, in an observer (between ticks and at a flush) and while a
  cursor is open.
- coalesced spawn runs give the same values, stamps, events and links as their operations applied one at a time: a
  per-spawn relationship add, a run removing a template component, a run overwriting or removing the template's
  relationship, a run holding an observed removal, and a dead per-spawn `DESTROY_SOURCE` target under a live
  template; recipe spawns, bare spawns and `create()` runs interleave in one buffer.

End-to-end tests (`ecs-tests`):

- `world.spawn` and `commands.spawn` give entities with exactly the template's components and values; spawns in one
  buffer resolve to real handles in buffer order, mixed with `commands.create()`; `world.spawn` during a tick, from
  an observer and while a cursor is open throws; `world.commands().spawn` is applied at the last close;
  `commands.spawn` on a buffer whose owner is not running (a system's buffer kept and used by another system or
  between ticks, `world.commands()` with no cursor open) throws `IllegalStateException` and records nothing;
- per-spawn values: the recipe pattern from a system and between ticks; the overwrite does not move the entity;
- `@Added`/`@Changed` systems see spawned entities once, including `@Added` on a tracked tag of the template (whose
  table has only an `added` column for it); a per-spawn overwrite between ticks is seen by `@Changed`;
- observers, in-tick case: `@OnCreate` then `@OnAdd` per component fire once, with the overwritten values, for
  `commands.spawn` and for `world.commands()` at the last close;
- observers, between-ticks case: `world.spawn` fires `@OnCreate` and `@OnAdd` with the template's values before it
  returns; the recipe's immediate add then fires no event and stamps `changed`;
- relationships: a template with a live target links each spawn and follows the policy when the target is later
  destroyed; a per-spawn target added after the spawn links under each carrier; with a target that died after
  `build()`, for each policy (`REMOVE`, `DESTROY_SOURCE`, `NONE`) and for both `world.spawn` (always
  `IllegalArgumentException`, world unchanged) and `commands.spawn` (the resulting components, list membership,
  events fired and stamps, as stated in the scope, the recipe's later add skipped under `DESTROY_SOURCE`);
- templates built in a host's `@Inject` constructor before engine build, then spawned from systems; one of the
  template's components is tracked by a `@Changed` system, so engine build allocates its stamp columns in the cached
  target table but not in the template table, and spawned rows carry the right `added` and `changed` stamps.

## Acceptance criteria

### Functional

- `./mvnw verify` passes with all the tests above; earlier milestones' tests still pass.

### Performance

Harness rules and method names of Milestone 1 (vision §8.5): a single-shape benchmark has `accessor` /
`accessorBaseline` and `field` / `fieldBaseline`, its threshold applies to each shape, and `accessor` / `field` is
reported; both report the ratios to `idiomaticBaseline`. `TemplateBenchmark` in `ecs-benchmarks` is single-shape,
both shapes, with a `@Param case`: `Position`, `Velocity`, `Health` and `Sprite` (with a reference member) are
declared in the benchmark's shape. Steady population of 100k entities; each tick a system destroys the 1 % oldest and
spawns 1k from a template of those four data components and two tags, with a per-spawn `Position`. Each shape's
baseline inserts the same rows by hand into arrays of the same layout (one cell copy per column from a one-row source,
entity records updated) and writes the per-spawn value through a reusable instance of that shape; the idiomatic
baseline writes the columns directly.

- `spawnCommands`: spawning through `commands.spawn` and the recipe: ≥ 0.80.
- `spawnWorld`: the same between ticks with `world.spawn` and a store from `world.store`: ≥ 0.80.
- `spawnVersusAdds`: the same entities built with `commands.create()` and six adds (the four data components and the
  two tags; the `Position` add carries the per-spawn value, with no extra overwrite): `spawnCommands` is at least
  2 times faster, in each shape (the ratio `spawnCommands` / `spawnVersusAdds` is reported).
- `spawnObservedTracked`: `spawnCommands` with an `@OnAdd(Health)` observer and `Position` tracked: ≥ 0.80 of a
  baseline that also writes the stamp columns of the inserted rows and of the per-spawn overwrite, and calls the same
  observer method in one batched loop per round with a reusable instance of the shape, as Milestone 8's
  `ObserverBenchmark.churnObserved` does.

Every case's workload allocates exactly 0 bytes over N ticks after warm-up, counted per thread as Milestone 1's
harness does ([benchmark-criteria](../decisions/benchmark-criteria.md)); JMH's `-prof gc` is not a criterion. The
exact zero-allocation test in `ecs-tests` is extended with `commands.spawn` and `world.spawn` with per-spawn values,
tracked components, observers and a relationship component, and still measures exactly 0 bytes over N ticks.
Building a template is setup and may allocate (§8.6): no throughput or allocation criterion applies to it; that
spawning needs no transition lookup is checked by the unit test above. The gates of the earlier benchmarks whose
paths this milestone touches (the command buffer's apply and `WorldImpl`'s structural calls) still hold.
