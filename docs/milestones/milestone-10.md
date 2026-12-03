# Milestone 10: Templates

## Affected by component-shapes

[component-shapes](../decisions/component-shapes.md) changes the passages below; this milestone is
revised before its own plan. Line numbers refer to this file.

- Lines 26–27, 123: `with(value)` copies "a data component's fields" → its stored members (fields and accessor
  columns), read through the component's own members.
- Lines 28–30: `new Enemy()` and "defaults are spelled `with(new C())`": `Enemy` is an interface in the vision; a
  default of any shape is `with(world.newValue(C.class))`, a detached `$C$$Impl` holding the defaults.
- Lines 78–80: the provisional-handle check on "every `@EntityRef` field" → every `@EntityRef` member, accessors
  included.
- Lines 151–155: `final class Bow` → non-final; "required: defaults and descriptors use it" is stale: `$C$$Impl`
  calls the no-argument constructor, or else the only non-private one with zero-valued arguments.
- Lines 161–162, 176, 182, 188–189: `new Position()`, `new Velocity()`, `position.x = x` →
  `world.newValue(...)`, `position.x(x)` (accessor interfaces, as vision §7.12 shows).
- Lines 216–217: `final class Turret`/`Hull` → non-final (`Hull`, a tag, may be an empty interface).
- Lines 321–332: the flyweight-structured baseline (per-spawn value "through a flyweight") → one baseline per
  component shape.
- Line 335: `gc.alloc.rate.norm` < 0.01 B/op → exact per-thread allocation counts over N ticks.

## Scope

- **Template builder** (vision §7.12, [templates](../decisions/templates.md)): `world.template()` returns a
  `Template.Builder`; `with(value)` copies a data component's fields in (references shallowly, through its
  descriptor, looked up by class: setup-time), `tag(Class)` adds a tag, `build()` returns an immutable `Template`.
  Adding a component twice keeps the last value. `with` given a tag instance adds that tag, as `world.add(entity,
  new Enemy())` does (Milestone 2); `tag` given a data component class throws `IllegalArgumentException` pointing to
  `with` (defaults are spelled `with(new C())`), so a relationship can only be added with a value, never by class (it
  has no default target); a class or value that is not a component throws
  `IllegalArgumentException`. An empty template (`world.template().build()`) is legal: spawning it is a create. Like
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
  into `world.commands()` while a cursor is open). A spawn creates the entity and inserts one row into the cached target
  table with one `System.arraycopy` per column from the template's row: no transition lookup, no allocation, no per-type
  code. `world.spawn` is structural: it throws `IllegalStateException` during a tick, while a cursor is open and when
  called from an observer (Milestone 8's rule). `commands.spawn` checks the buffer's `recording` flag first, like every
  recording call (Milestone 2: `IllegalStateException` unless the buffer's owner runs), then records the operation with
  the template in a preallocated operand column and returns a provisional handle (Milestone 2), resolved at the flush in
  buffer order like `commands.create()` (a create for Milestone 2's resolution rule). Spawning a template built by
  another world throws `IllegalArgumentException` (one reference comparison).
- **Per-spawn values** (§7.12 *Per-spawn values*): adding a component the spawned entity already has overwrites it in
  place (Milestone 2), so a parameterized recipe is a plain method of an injected class taking the caller's
  `Commands` and stores; nothing new is needed beyond spawning, and this milestone tests and benchmarks the pattern.
  A relationship whose target varies per spawn stays out of the template and is added per spawn (one add, one row
  move): a template's relationship target is fixed when the template is built.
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
  rule for values outside buffers to every `@EntityRef` field of the value, relationship or not: a provisional
  handle throws `IllegalArgumentException`. Template rows are in no flush, so a provisional handle copied in would
  never be remapped and would reach every spawned row. A plain `@EntityRef` field may hold a dead handle or `0L`, as
  in `world.add`.
- **Spawns and relationships** (§7.10, Milestone 9): each relationship component of the template links the new entity
  into its target's list. `with` also rejects a relationship value whose target is not alive at that moment (`0L`
  included) with `IllegalArgumentException`, since a dead target can never become alive again. The target may die
  after `build()`, so each spawn checks it again (one generation compare per relationship component of the template):
  - `world.spawn` with a dead target throws `IllegalArgumentException` before any change: no entity, no event;
  - at a flush, Milestone 9's rule for an add with a dead target applies to the spawned row, in the same round: `REMOVE`
    drops the relationship (the row is inserted, then moved through an ordinary transition to the table without it,
    created and cached the first time like any transition; no event and no stamp for the relationship, events and stamps
    for the other components as above); `DESTROY_SOURCE` destroys the spawned entity (its provisional handle resolves to
    the now dead handle; as for an add followed by a destroy in one round, Milestone 8 fires only `@OnRemove` per
    component, then `@OnDestroy`, with the template's values, and later operations on the entity in the buffer, such as
    the recipe's add, are skipped); `NONE` stores the value unlinked, with the usual events and stamps.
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
- `ecs-processor`: nothing new (templates use the descriptors' columns and copy statics of Milestone 1).
- `ecs-tests`: end-to-end template tests; the exact zero-allocation test extended.
- `ecs-benchmarks`: `TemplateBenchmark`.
- `ecs-testing`: unchanged. No POM changes.

## API sketch

```java
package be.imgn.ecs;

public final class Template {                      // immutable; no public constructor
    public Builder derive();                       // ISE during a tick or from an observer

    public interface Builder {
        Builder with(Object component);            // copies the fields in; replaces a value already present;
                                                   // a tag instance adds the tag; IAE: not a component, a
                                                   // provisional handle in any @EntityRef field, or a
                                                   // relationship whose target is not alive
        Builder tag(Class<?> tag);                 // IAE: a data component (use with) or not a component
        Template build();                          // ISE during a tick, from an observer, or while a cursor
                                                   // opened between ticks is open
    }
}

public interface World {                           // extended
    Template.Builder template();                   // ISE during a tick or from an observer
    long spawn(Template template);                 // ISE during a tick, while a cursor is open, or from an observer;
                                                   // IAE: another world's template, or a relationship target dead
}

public final class Commands {                      // Milestone 2's class, plus:
    public long spawn(Template template);          // a provisional handle, resolved at the flush; ISE unless
                                                   // the buffer's owner runs; IAE: another world's template
}
```

## Usage examples

Building templates at setup, one derived from another:

```java
@Component
public final class Bow {
    public int damage;

    public Bow() {}                       // required: defaults and descriptors use it (§3.2)
    public Bow(int damage) { this.damage = damage; }
}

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

Relationships: a fixed target inside the template, or a per-spawn target added after the spawn:

```java
@Component public final class Turret { public int ammo; }   // a data component
@Component public final class Hull {}                        // a tag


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
        parents.add(commands, entity, mount);    // one add, one row move at the flush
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
  `tag`, a non-component
  class or value, a provisional handle in a plain `@EntityRef` field (Milestone 9's `Owner`) and in a relationship
  value, a dead target (`0L` included) in a relationship value, a template of another world all throw
  `IllegalArgumentException`; a dead handle or `0L` in a plain `@EntityRef` field is accepted;
- state checks, all throwing `IllegalStateException` and leaving the world's tables and match arrays unchanged:
  `world.template()` during a tick and from an observer; `template.derive()` in a system and in an observer;
  `build()` of a builder kept from setup, in a system, in an observer (between ticks and at a flush) and while a
  cursor is open.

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

`TemplateBenchmark` in `ecs-benchmarks`, under Milestone 1's harness rules. Steady population of 100k entities; each
tick a system destroys the 1 % oldest and spawns 1k from a template of four data components (`Position`, `Velocity`,
`Health`, `Sprite` with a reference field) and two tags, with a per-spawn `Position`. The flyweight-structured
baseline inserts the same rows by hand (one `System.arraycopy` per column from a one-row source, entity records
updated) and writes the per-spawn value through a flyweight; the idiomatic baseline writes the columns directly.

- `spawnCommands`: spawning through `commands.spawn` and the recipe: ≥ 0.80 of the flyweight baseline.
- `spawnWorld`: the same between ticks with `world.spawn` and a store from `world.store`: ≥ 0.80.
- `spawnVersusAdds`: the same entities built with `commands.create()` and six adds (the four data components and the
  two tags; the `Position` add carries the per-spawn value, with no extra overwrite): `spawnCommands` is at least
  2 times faster.
- `spawnObservedTracked`: `spawnCommands` with an `@OnAdd(Health)` observer and `Position` tracked: ≥ 0.80 of a
  flyweight baseline that also writes the stamp columns of the inserted rows and of the per-spawn overwrite, and
  calls the same observer method in one batched flyweight loop per round, as Milestone 8's
  `ObserverBenchmark.churnObserved` does.

The ratio to the idiomatic baseline is reported for each case. `gc.alloc.rate.norm` < 0.01 B/op per tick in steady
state for every case. The exact zero-allocation test in `ecs-tests` is extended with `commands.spawn` and
`world.spawn` with per-spawn values, tracked components, observers and a relationship component, and still measures
zero bytes over N ticks. Building a template is setup and may allocate (§8.6): no throughput or allocation criterion
applies to it; that spawning needs no transition lookup is checked by the unit test above.
