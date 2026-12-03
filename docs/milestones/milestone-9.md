# Milestone 9: Relationships

## Affected by component-shapes

[component-shapes](../decisions/component-shapes.md) changes the passages below; this milestone is
revised before its own plan. Line numbers refer to this file.

- Lines 27–28, 378: `@EntityRef` goes on a `long` field or on the getter of a `long` accessor pair; the published
  layout records per column the member name, shape, type, kind and the flag (no longer a "field layout").
- Lines 31–42, 210: checks and remapping per `@EntityRef` field apply per `@EntityRef` member, accessor columns
  included; "flyweight write-backs" (41) → field write-backs and accessor writes.
- Lines 43–46, 379: a relation's target must be a non-final `long` field of a class (an accessor setter would
  bypass the reverse index); an accessor target is a compile error; other members may be of either shape.
- Lines 70–75, 119–121: descriptor statics `store`/`storeBack`/`storeChanged` → value copy through the
  component's own members (target included on adds) and a `$C$$Impl` field write-back that skips the target field.
- Lines 201–235: the `$Targets$$Store` sketch passes column arrays to those statics; it copies through members.
- Lines 154–159, 244–272, 277–279: `public final class` components → non-final (`Leader` may be an empty
  interface); `new ChildOf()`, `new Owner()`, `new Local()` (286–287, 310–311, 342) need concrete classes.
- Line 350: Milestone 1's "field layouts, write-back statics" → column layouts and `$C$$Impl`.
- Lines 372–376, 403: tests of `storeBack`/`storeChanged` and "flyweight write-backs" → the new copy and
  write-back paths, for both shapes.
- Lines 428–433, 446: flyweight baselines → one per component shape; `gc.alloc.rate.norm` → exact per-thread
  allocation counts.

## Scope

- **`@EntityRef`** (vision §7.10, §7.3, §4.1): marks a `long` field of any component as an entity reference. The
  descriptor's field layout records the flag per column (and so does the layout hash wherever layouts are hashed).
- **Provisional handles in values** (§7.3 *Provisional handles*): Milestone 2 gives every buffer sequences that never
  reset and a per-flush accepted range, and rejects with `IllegalArgumentException` a provisional handle outside its
  buffer's range. This milestone applies the same check to every `@EntityRef` field of a value recorded into a buffer
  (`Store.add(commands, ...)`), when it is recorded: one bit test per reference field, the range check only when bit
  63 is set, and only for components with `@EntityRef` fields. A handle kept from an earlier flush is therefore
  rejected even when the same buffer has since issued as many sequences; the IAE is thrown in the recording system,
  so the tick fails and the buffers recorded since the last flush are discarded (Milestone 2). At the
  flush, every `@EntityRef` column of a recorded value with bit 63 set is mapped to its real handle through Milestone
  2's mapping (indexed by sequence minus the start of the buffer's range), under Milestone 2's resolution rule: one
  compare against the creating buffer's apply position, `IllegalStateException` when that buffer has not yet
  applied the create (Milestones 8 and 11 say when that can happen). Outside buffers
  (`world.add`, the immediate `Store.add` between ticks), a provisional handle in an `@EntityRef` field throws
  `IllegalArgumentException`. Flyweight write-backs and `Store.write` do not check it (keeping a provisional handle
  past its flush is invalid, §7.3).
- **`@Relation`** (§7.10): marks a component with exactly one `@EntityRef long` field, its target; other fields are
  ordinary data. `onTargetDestroyed` takes `OnTargetDestroyed.REMOVE` (the default), `DESTROY_SOURCE` or `NONE`. An
  entity has at most one instance of each relationship component. A relationship has no meaningful default target
  (`0L`), so a value-less add of a relationship component (`store.add(commands, entity)`, `store.add(entity)`,
  `world.add(entity, ChildOf.class)`) throws `IllegalArgumentException` when called.
- **Reverse index** (§7.10): per relationship component, an intrusive doubly linked list through `int[]` arrays indexed
  by entity index: the first source and the target generation the list belongs to, per target; next and previous,
  per source (a sentinel when unlinked). Sources are linked at the head (walks visit the most recently linked first)
  when the relationship is added, unlinked when it is removed or the source destroyed, in O(1); unlinking never
  touches a head whose stored generation differs from the target generation in the source's value, so a stale source
  never edits the list of a recycled index. A relationship's arrays are allocated on its first link, sized to the
  entity records, then grow with them, so they never allocate in steady state and an unused relationship (`ChildOf`
  in a world without hierarchies) costs one null check per destroy.
- **Target destruction** (§7.10): destroying a target applies the policy to each source of each of its lists
  (relationship components in id order, each list in list order; sources destroyed by a cascade are appended to the
  worklist and processed in worklist order, FIFO, so cascades proceed breadth-first), through a world-owned worklist (no
  recursion, so deep hierarchies cannot overflow the stack) that grows with the entity records like the index arrays, so
  it never grows in steady state. `REMOVE` removes the relationship from the source, `DESTROY_SOURCE` destroys the
  source (cascading to its own sources), `NONE` keeps the source's stale value. Whatever the policy, the list is
  unlinked. Every removal and destruction a policy causes is part of the same round and raises its observer events
  (Milestone 8). An entity that is its own target is destroyed once.
- **Adding with a dead target**: between ticks it throws `IllegalArgumentException`. At a flush (the target may have
  died earlier in the same flush) the policy applies as if the target had just been destroyed: for a source without
  the relationship, `REMOVE` drops the add, `DESTROY_SOURCE` destroys the source and `NONE` stores the value unlinked.
  For a source that has it (re-targeting), `REMOVE` removes the existing relationship (raising its `@OnRemove`
  events), `DESTROY_SOURCE` destroys the source, and `NONE` unlinks the source from its old list and stores the new,
  stale value.
- **Re-targeting** (§7.10): the target column is never written back by a flyweight or `Store.write`. A relationship's
  descriptor therefore has two writing statics. Milestone 1's `store` stays complete, target included, and serves
  every add: recording into a buffer (`Store.add(commands, ...)`), the immediate `Store.add`, `world.add` (through
  `copyIn`) and template building (Milestone 10). A separate generated static, `storeBack`, writes every column but
  the target and serves only the write-back path: flyweight write-backs of systems and observers, and `Store.write`
  on an untracked table; Milestone 7's `storeChanged`, used only on that path, skips the target too. Re-targeting adds
  the relationship again (`Store.add` through `Commands`, or between ticks): the overwrite of Milestone 2 relinks the
  source at the head of the new target's list, stamps `changed` (Milestone 7) and fires no `@OnAdd` (Milestone 8). An
  add whose target equals the current one overwrites the other fields and stamps `changed`, but keeps the source in
  place in its list (no unlink, no relink), so walk order changes only with targets.
- **`RelationStore<C>`** (§7.10, [typed-stores](../decisions/typed-stores.md)): an abstract `Store<C>` adding
  `firstSource(target)` and `nextSource(source)`, returning `0L` at the end. Both are `final`, implemented once over
  the world's index keyed by the store's component id (no per-relationship override, so a generic walk helper stays
  monomorphic). It walks the index without cursor state,
  so walks nest and recurse. `firstSource` rejects a provisional handle (`IllegalArgumentException`) and returns `0L`
  for a target that is dead or whose index was recycled (generation check); `nextSource` throws
  `IllegalArgumentException` for a source that is stale or not linked. The processor generates `$C$$Store extends
  RelationStore<C>` for relationship components. It inherits every `Store` rule of Milestones 2 and 8 (recording calls
  check the buffer's `recording` flag first and throw `IllegalStateException` unless its owner runs; a parameter
  store's `write` likewise only during its owner's run; immediate structural calls only between ticks and outside
  observers, each one round). As a system or observer parameter,
  `RelationStore<C>` writes and `@Read RelationStore<C>` reads (§7.11); a `Store<C>` parameter of a relationship
  component receives the same generated class, and declaring both `Store<C>` and `RelationStore<C>` for one `C` is a
  compile error, like `Store<C>` twice. During a tick the index is frozen with the structure.
- **`world.relationStore(C.class)`** (§7.10): loop code's typed walk between ticks, without a cast. It returns the same
  instance as `world.store(C.class)`, throws `IllegalStateException` during a tick and from an observer like it
  (Milestone 8's observer guard), and throws `IllegalArgumentException` for a class that is not a `@Relation`. Its
  `Class<C>` to `RelationStore<C>` conversion reuses the solution Milestone 2's gate settles for `world.store`.
- **`ChildOf`** (§7.10, §5): `be.imgn.ecs.ChildOf`, `@Relation(onTargetDestroyed = DESTROY_SOURCE)` with
  `@EntityRef public long parent`, compiled by ecs-processor in the `ecs` module's own build (below).
- **Build order** (§5): `ecs` already runs the reactor's `ecs-processor` since Milestone 4 (shipped phases), which
  verified it and recorded the outcome in a decision record. `ChildOf` follows the same outcome, and that record is
  extended to mention it. If Milestone 4 took the fallback, it applies here too: `ecs` carries hand-written
  `$ChildOf$$Component` and `$ChildOf$$Store`, and `ecs-tests` compiles `ChildOf`'s source through ecs-processor and
  asserts that the generated sources equal them.
- **Checkstyle hook** (§10.5): `checkstyle.visibility.ignoredAnnotations=be.imgn.ecs.EntityRef` in `ecs`, so
  `ChildOf`'s public field passes `VisibilityModifier` without an override.
- Processor checks (see *Test requirements*); `RelationshipBenchmark`; the exact zero-allocation test extended.

## Non-goals

- Relationship components in templates and spawned rows linked into the index: Milestone 10.
- Remapping `@EntityRef` fields when loading a snapshot into a non-empty world: Milestone 12.
- Multi-target relationships of one kind per entity (pairs): not provided (§7.10).
- Preventing cycles: not provided; cascades terminate because each entity is destroyed once, and recursive walks over
  a cycle are the caller's concern.

## Modules

- `ecs-processor`: reads `@EntityRef` and `@Relation` (`AnnotationReader.enumConstant` for the policy); records the
  reference flag and the relationship metadata (target column, policy) in descriptors; generates `storeBack` (and a
  `storeChanged` without the target) for relationships and uses them only on the write-back path; generates
  `RelationStore` subclasses for relationships; adds the record-time check to the `add(commands, ...)` of every store
  whose component has `@EntityRef` fields; resolves `RelationStore<C>` parameters; adds the checks below.
- `ecs`: `@EntityRef`, `@Relation`, `OnTargetDestroyed`, `RelationStore`, `ChildOf`; the reverse index, policies and
  worklist in the world's storage; remapping in the flush; `world.relationStore`. POM: the Checkstyle property only
  (`ecs-processor` is on its processor path since Milestone 4). `ChildOf`'s descriptor is registered like the
  runtime's own beans (Milestone 1).
- `ecs-tests`: end-to-end relationship tests, the `ChildOf` generated-source check if the fallback applies, the exact
  zero-allocation test extended.
- `ecs-benchmarks`: `RelationshipBenchmark`.
- `ecs-testing`: unchanged.

## API sketch

```java
package be.imgn.ecs;

@Target(ElementType.FIELD)
public @interface EntityRef {}

@Target(ElementType.TYPE)
public @interface Relation {
    OnTargetDestroyed onTargetDestroyed() default OnTargetDestroyed.REMOVE;
}

public enum OnTargetDestroyed { REMOVE, DESTROY_SOURCE, NONE }

public abstract class RelationStore<C> extends Store<C> {
    protected RelationStore(StoreSupport support, int componentId, boolean readOnly, @Nullable Commands owner);
    public final long firstSource(long target);         // 0L when none; IAE if provisional; ISE as read
    public final long nextSource(long source);          // 0L at the end; IAE if stale or not linked
}                                                       // both delegate to StoreSupport with the component id

@Component
@Relation(onTargetDestroyed = OnTargetDestroyed.DESTROY_SOURCE)
public final class ChildOf {
    @EntityRef
    public long parent;
}

public interface World {                                 // Milestones 1 and 2, extended
    <C> RelationStore<C> relationStore(Class<C> relationship);   // IAE if not a @Relation; ISE during a tick
}
```

SPI additions (`be.imgn.ecs.spi`, for generated code only):

```java
public abstract class ComponentDescriptor {             // Milestones 1 and 2, plus a second constructor, used by
    protected ComponentDescriptor(Class<?> type, ColumnKind[] columns,   // components with @EntityRef fields
                                  boolean[] entityRefs, int relationTarget,
                                  @Nullable OnTargetDestroyed onTargetDestroyed);
    public final boolean entityRef(int column);         // relative to the component's first column; the flush
                                                        // remaps these columns, the layout hash includes them
    public final int relationTarget();                  // the target column; -1 when not a relationship
    public final @Nullable OnTargetDestroyed onTargetDestroyed();   // null when not a relationship
}

public final class StoreSupport {                       // Milestones 2 and 7, plus:
    // recording time: ISE unless the buffer's recording flag is set (Milestone 2, checked first); IAE for a
    // provisional handle outside the buffer's accepted range; generated code calls it only when bit 63 is set
    // (handle < 0L), for each @EntityRef field of a recorded value; record() checks the flag as in Milestone 2
    public void checkReference(Commands commands, long handle);
    public void checkReference(long handle);            // outside buffers: IAE for any provisional handle
    // immediate add of a relationship: IAE when the target is provisional or not alive (0L included), checked
    // before anything changes; then as add(entity, componentId), plus the unlink from the old target's list and the
    // link at the head of the new one (neither when the target is unchanged); returns the row
    public int addRelation(long entity, int componentId, long target);
    public long firstSource(int componentId, long target);   // the index walk behind RelationStore
    public long nextSource(int componentId, long source);
}
```

The flush and `world.add` need no generated code for relationships: the flush remaps the columns `entityRef` flags
and links each applied relationship from the buffer's `relationTarget()` column, applying `onTargetDestroyed` when
the target is dead; `world.add(entity, value)` checks the target like `addRelation` (provisional or not alive:
`IllegalArgumentException`, the world unchanged) before any change, then moves the row, copies through `copyIn`
(complete) and links; target destruction reads the policies from the descriptors.

Generated: `$C$$Store extends RelationStore<C>` for each relationship component (the other stores of components
with `@EntityRef` fields get the same reference checks in their `add` methods); descriptors through the second
constructor; for relationships, `storeBack` and a `storeChanged` without the target. Sketch for `Targets` (below),
with columns `target` (`long`, the target) and `lockedFor` (`float`), simplified:

```java
public final class $Targets$$Store extends RelationStore<Targets> {
    @Override
    public void add(Commands commands, long entity, Targets value) {
        checkWritable();
        if (value.target < 0L) { stores.checkReference(commands, value.target); }   // one bit test per field
        int slot = stores.record(commands, entity, id);
        var buffer = stores.buffer(commands, id);
        $Targets$$Component.store(value, buffer.longs(0), buffer.floats(1), slot);   // complete: target included
    }

    @Override
    public void add(Commands commands, long entity) {      // likewise add(entity) and world.add(entity, Class)
        throw new IllegalArgumentException("a relationship is added with a value: " + Targets.class.getName());
    }

    @Override
    public void add(long entity, Targets value) {
        checkStructural();
        checkWritable();
        int row = stores.addRelation(entity, id, value.target);
        var table = /* the entity's table */;
        int c = table.column(id);
        $Targets$$Component.store(value, table.longs(c), table.floats(c + 1), row);
    }

    @Override
    public void write(long entity, Targets from) {          // untracked table; tracked: storeChanged (Milestone 7)
        /* locate, checks as Milestone 2 */
        $Targets$$Component.storeBack(from, table.floats(c + 1), row);   // the target column is not written
    }
}
```

## Usage examples

A user relationship, with data next to its target:

```java
@Component
@Relation                                   // REMOVE: losing the target removes Targets from the hunter
public final class Targets {
    @EntityRef
    public long target;
    public float lockedFor;
}
```

A plain reference and a relationship that keeps stale values:

```java
// Milestone 1's Target (and Milestone 7's Hunter) keep a plain long on purpose: a handle the runtime never checks,
// remaps or links, as Milestone 2's stale-provisional test needs; making it @EntityRef later would also make old
// snapshots unreadable (Milestone 12's type rules)

@Component
public final class Owner {                  // not a relationship: no index, no policy, remapped at flushes
    @EntityRef
    public long owner;
}

@Component
@Relation(onTargetDestroyed = OnTargetDestroyed.NONE)
public final class LastAttacker {           // keeps the dead attacker's handle; isAlive tells
    @EntityRef
    public long attacker;
}
```

Other types of the examples and benchmarks:

```java
@Component public final class Leader {}                            // a tag
@Component public final class Local { public float x, y; }         // offset from the parent
@Component public final class Global { public float x, y; }        // world position
```

Creating a hierarchy in one buffer (`commands.create()` plus adds), with provisional handles as values:

```java
public final class Squads {
    private final ChildOf childOf = new ChildOf();
    private final Owner owner = new Owner();

    @Update
    @Interval(10f)
    void spawnSquad(Commands commands, Store<ChildOf> parents, Store<Leader> leaders, Store<Owner> owners) {
        long leader = commands.create();
        leaders.add(commands, leader);
        long banner = commands.create();
        owner.owner = leader;                              // provisional in a plain @EntityRef field
        owners.add(commands, banner, owner);
        for (int i = 0; i < 4; i++) {
            long member = commands.create();
            childOf.parent = leader;                       // provisional: remapped at the flush
            parents.add(commands, member, childOf);
        }
    }
}
```

Walking a hierarchy recursively from its roots:

```java
public final class Transforms {
    private final Local local = new Local();
    private final Global global = new Global();

    @PostUpdate
    @Without(ChildOf.class)
    void propagate(@Read Local root, @EntityId long entity, @Read RelationStore<ChildOf> children,
                   @Read Store<Local> locals, Store<Global> globals) {
        visit(entity, root.x, root.y, children, locals, globals);
    }

    private void visit(long node, float x, float y, RelationStore<ChildOf> children, Store<Local> locals,
                       Store<Global> globals) {
        global.x = x;
        global.y = y;
        globals.write(node, global);
        for (long child = children.firstSource(node); child != 0L; child = children.nextSource(child)) {
            locals.read(child, local);
            visit(child, x + local.x, y + local.y, children, locals, globals);
        }
    }
}
```

Between ticks: counting children, re-parenting and destroying a subtree.

```java
var children = world.relationStore(ChildOf.class);   // once, at setup; same instance as world.store(ChildOf.class)
int count = 0;
for (long child = children.firstSource(ship); child != 0L; child = children.nextSource(child)) {
    count++;
}

var childOf = new ChildOf();
childOf.parent = newParent;
world.add(entity, childOf);       // re-targets: relinked under newParent, Global and Local untouched
world.destroy(root);              // DESTROY_SOURCE: the whole tree goes, @OnDestroy observers see each entity
```

## Dependencies

- Milestone 1: descriptors and field layouts, write-back statics, entity records and generations, `World`, the
  runtime's bean registration.
- Milestone 2: `Commands`, provisional handles with never-reset sequences, per-flush accepted ranges and the flush's
  mapping, the overwrite rule, typed stores, `world.store` and its conversion, failure semantics.
- Milestone 3: aspects (`@Without(ChildOf.class)`), `@Nullable` relationship parameters.
- Milestone 4: interval and no-entity systems, phases, used by the examples and tests; `ecs-processor` on `ecs`'s
  processor path and the build-order decision record.
- Milestone 7: stamps on re-targeting; `storeChanged`, generated here without the target column for relationships;
  `StoreSupport` as extended there.
- Milestone 8: removal and destruction events raised by policies, captured in the same round; the observer guard on
  store calls.

## Prerequisites from gaia and inject

Relies on published gaia-processing 0.2.0 (`AnnotationReader.enumConstant(String)`, which needs no enum class on the
processor path, `Diagnostics`, the `source` model) and inject 0.2.0 as in Milestone 1. The Checkstyle hook property
exists in the published parent `2026-12-01`. Missing: none.

## Test requirements

Processor tests (gaia-processing-testing):

- `@Relation` components get a `RelationStore` subclass; `store` writes the target column, `storeBack` and
  `storeChanged` skip it; buffer recording, the immediate `add` and the descriptor's `copyIn` call `store`, write-backs
  and `write` call `storeBack` or `storeChanged`; every store of a component with `@EntityRef` fields (`Owner`
  included) has the bit-63 test and `checkReference` call in `add(commands, ...)`; the `@EntityRef` flag is in the
  layout; each `onTargetDestroyed` constant, and the default when absent, is read
  through `enumConstant` into the descriptor; output compiles without warnings;
- compile errors: `@EntityRef` on a field that is not `long` or not a component field; `@Relation` on a class that
  is not a `@Component`; a `@Relation` component with no `@EntityRef` field (a tag included) or with several;
  `RelationStore` raw, with a wildcard, or with a non-component argument; a `RelationStore<C>` parameter of a
  component that is not a relationship; `Store<C>` and `RelationStore<C>` for the same `C` in one system.

Runtime unit tests (`ecs`): link, unlink and relink in O(1) for heads, middles and tails; head generation checks
after index recycling and with stale sources; index arrays allocated on first link and grown with the entity records;
the worklist on a 100k-deep chain.

End-to-end tests (`ecs-tests`):

- each policy on target destruction, between ticks and at a flush, with cascades over several levels; the list is
  unlinked under `NONE`; a recycled target index has no sources; a self-referencing relationship destroyed; the
  order of policy application (relationship components in id order, each list in list order, cascaded sources in
  FIFO worklist order) as seen by observers;
- adding with a dead target: exception between ticks, the world unchanged (no row moved, no value written, no link)
  for `world.add` and the immediate `Store.add`; at a flush, each policy for a new relationship and for a
  re-targeting add (`REMOVE` removes the existing relationship with its `@OnRemove` event, `NONE` unlinks from the
  old list);
- a value-less add of a relationship component throws, through `Commands`, a store between ticks and `world.add`;
- recording through a `RelationStore` (`add` with a provisional target included) into a buffer whose owner is not
  running throws `IllegalStateException` before the reference check, and records nothing;
- adds carry the target: a relationship recorded through `Commands`, added through the immediate `Store.add` and
  through `world.add` is linked under its target and reads back with that target;
- re-targeting through `Commands` and between ticks raises no `@OnAdd`, while the first add of the relationship
  raises one; an add with an unchanged target keeps the walk order and stamps `changed`; flyweight write-backs and
  `Store.write` leave the target unchanged and write the other fields;
- a hierarchy created in one buffer (`commands.create()` plus adds) with provisional parents, across several buffers
  of one flush and with `@Flush`; non-relationship `@EntityRef` fields remapped too; provisional handles rejected
  outside buffers;
- a provisional handle recorded in tick 1 and kept in a host field, then used in an `@EntityRef` value in tick 2
  after the same buffer has created at least as many handles: `IllegalArgumentException` at recording, the tick fails
  and the buffers recorded since the last flush are discarded (Milestone 2), what an earlier `@Flush` applied staying;
- nested and recursive walks; `nextSource` on a stale or unlinked source throws; `firstSource` with a provisional
  handle throws; `world.relationStore` throws during a tick, from an observer (between ticks and during a tick, as
  in Milestone 8's observer-guard test) and for a class that is not a `@Relation`, and returns the instance
  `world.store` returns;
- observer events caused by policies, in the same round; `@Changed(ChildOf.class)` after re-targeting;
- `ChildOf` from the `ecs` jar works in user code; the build-order verification (or the fallback's source check);
  the `ecs` build passes Checkstyle with `ChildOf` and the hook property.

## Acceptance criteria

### Functional

- `./mvnw verify` passes from a local repository with no `be.imgn.ecs` artifact; all tests above pass; `ChildOf`
  passes Checkstyle with the hook property and no suppression.

### Performance

Milestone 1's harness rules apply. `RelationshipBenchmark` in `ecs-benchmarks`; the flyweight-structured baseline
implements the same intrusive lists and operations by hand over the same arrays, the idiomatic baseline without
flyweights. Forests with `Local`, `Global` and `ChildOf`: 100k entities as 100 roots with fan-out 8, and 1M entities
as 1,000 roots with fan-out 8.

- `walk`: the `propagate` system above over the whole forest, at 100k and 1M: ≥ 0.90 of the flyweight baseline.
- `iterateWithRelation`: the Milestone 1 per-entity benchmark over the 100k and 1M forests with `@Read ChildOf` as
  an extra parameter: ≥ 0.90.
- `reparent`: 1 % of the entities of the 100k forest re-targeted per tick through `Commands`: ≥ 0.80.
- `destroyAndRespawn`: per tick, 10 subtrees of about 100 entities destroyed (`DESTROY_SOURCE` cascades) and as many
  created in one buffer (`commands.create()` plus adds) with provisional parents: ≥ 0.80.
- `destroyWithRemove`: the same with a `REMOVE` relationship, so each source loses the component (a row move): ≥
  0.80.
- `destroyBetweenTicks`: `world.destroy(root)` of a 100-entity subtree and its respawn through `World`, between
  ticks: reported.

The Milestone 1 and Milestone 2 gates (`CommandsBenchmark` and `WorldChurnBenchmark` included) still hold with
`ChildOf` registered and unused. The ratio to the idiomatic baseline is reported for each case.
`gc.alloc.rate.norm` < 0.01 B/op per tick in steady state for every case. The exact zero-allocation test in
`ecs-tests` is extended with walks, re-targeting, cascading destruction, provisional remapping and policy-driven
observer events, and still measures zero bytes over N ticks.
