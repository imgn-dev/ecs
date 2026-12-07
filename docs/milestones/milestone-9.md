# Milestone 9: Relationships

## Scope

- **`@EntityRef`** (vision §7.10, §7.3, §4.1): marks a `long` member of any component as an entity reference: a
  `long` field, or the getter of a `long` accessor pair ([component-shapes](../decisions/component-shapes.md)). The
  descriptor's `LAYOUT` constant records the flag on the member's line (beside its shape, name, kind and type), and the
  descriptor publishes it per column (`entityRef(column)`), so wherever layouts are compared or hashed (Milestone 12)
  the flag is part of them.
- **Provisional handles in values** (§7.3 *Provisional handles*): Milestone 2 gives every buffer sequences that never
  reset and a per-flush accepted range, and rejects with `IllegalArgumentException` a provisional handle outside its
  buffer's range. This milestone applies the same check to every `@EntityRef` member of a value recorded into a buffer
  (`Store.add(commands, ...)`), when it is recorded: after the value is copied into its row of the buffer's table of
  the component, one bit test per reference column of that row, the range check only when bit 63 is set, and only for
  components with `@EntityRef` members; a value that fails is dropped from the buffer (Milestone 2's `unrecord`) before
  the exception propagates. A handle kept from an earlier flush is therefore rejected even when the same buffer has
  since issued as many sequences; the IAE is thrown in the recording system, so the tick fails and the buffers recorded
  since the last flush are discarded (Milestone 2). At the flush, every `@EntityRef` cell of a recorded value with bit
  63 set is mapped to its real handle through Milestone 2's mapping (indexed by sequence minus the start of the
  buffer's range), under Milestone 2's resolution rule: one compare against the creating buffer's apply position,
  `IllegalStateException` when that buffer has not yet applied the create (Milestones 8 and 11 say when that can
  happen). Outside buffers (`world.add`, the immediate `Store.add` between ticks), a provisional handle in an
  `@EntityRef` member throws `IllegalArgumentException`, the world unchanged. Field write-backs, accessor writes and
  `Store.write` do not check it (keeping a provisional handle past its flush is invalid, §7.3).
- **`@Relation`** (§7.10): marks a component class with exactly one `@EntityRef` member, its target, which must be a
  non-final `long` field: an accessor setter writes its cell directly and would bypass the reverse index, so an
  accessor target, and `@Relation` on an interface, are compile errors. Other members are ordinary data, of either
  shape. `onTargetDestroyed` takes `OnTargetDestroyed.REMOVE` (the default), `DESTROY_SOURCE` or `NONE`. An entity has
  at most one instance of each relationship component. A relationship has no meaningful default target (`0L`), so a
  value-less add of a relationship component (`store.add(commands, entity)`, `store.add(entity)`,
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
  (Milestone 8), captured through the same hooks as any other removal or destruction. An entity that is its own target
  is destroyed once.
- **Adding with a dead target**: between ticks it throws `IllegalArgumentException`. At a flush (the target may have
  died earlier in the same flush) the policy applies as if the target had just been destroyed: for a source without
  the relationship, `REMOVE` drops the add, `DESTROY_SOURCE` destroys the source and `NONE` stores the value unlinked.
  For a source that has it (re-targeting), `REMOVE` removes the existing relationship (raising its `@OnRemove`
  events), `DESTROY_SOURCE` destroys the source, and `NONE` unlinks the source from its old list and stores the new,
  stale value.
- **Re-targeting** (§7.10): the target field is never written back by a write-back or `Store.write`. Every add copies
  the value complete, through the component's own members, target included: `$C$$Impl.$copyIn`, used by recording into
  a buffer (`Store.add(commands, ...)`), the immediate `Store.add`, `world.add` (through the descriptor's `copyIn`) and
  template building (Milestone 10). The write-back path skips the target field: for a relationship, `$C$$Impl`'s field
  write-back `$store()` and Milestone 7's comparing `$storeChanged()` (systems' and observers' write-backs) leave the
  target's cell alone, and `Store.write` copies through a generated `$copyInBack` (untracked table) or Milestone 7's
  `$copyInChanged` (tracked table), both of which skip the target. Re-targeting adds the relationship again
  (`Store.add` through `Commands`, or between ticks): the overwrite of Milestone 2 relinks the source at the head of
  the new target's list, stamps `changed` (Milestone 7) and fires no `@OnAdd` (Milestone 8). An add whose target
  equals the current one overwrites the other members and stamps `changed`, but keeps the source in place in its list
  (no unlink, no relink), so walk order changes only with targets.
- **`RelationStore<C>`** (§7.10, [typed-stores](../decisions/typed-stores.md)): an abstract `Store<C>` adding
  `firstSource(target)` and `nextSource(source)`, returning `0L` at the end. Both are `final`, implemented once over
  the world's index keyed by the store's component id (no per-relationship override, so a generic walk helper stays
  monomorphic). It walks the index without cursor state, so walks nest and recurse. `firstSource` rejects a
  provisional handle (`IllegalArgumentException`) and returns `0L` for a target that is dead or whose index was
  recycled (generation check); `nextSource` throws `IllegalArgumentException` for a source that is stale or not
  linked. The processor generates `$C$$Store extends RelationStore<C>` for relationship components. It inherits every
  `Store` rule of Milestones 2 and 8 (recording calls check the buffer's `recording` flag first and throw
  `IllegalStateException` unless its owner runs; a parameter store's `write` likewise only during its owner's run;
  immediate structural calls only between ticks and outside observers, each one round). As a system or observer
  parameter, `RelationStore<C>` writes and `@Read RelationStore<C>` reads (§7.11); a `Store<C>` parameter of a
  relationship component receives the same generated class, and declaring both `Store<C>` and `RelationStore<C>` for
  one `C` is a compile error, like `Store<C>` twice. During a tick the index is frozen with the structure.
- **`world.relationStore(C.class)`** (§7.10): loop code's typed walk between ticks, without a cast. It returns the same
  instance as `world.store(C.class)`, throws `IllegalStateException` during a tick and from an observer like it
  (Milestone 8's observer guard), and throws `IllegalArgumentException` for a class that is not a `@Relation`. Its
  `Class<C>` to `RelationStore<C>` conversion goes through `world.store`'s private helper (typed-stores) and a checked
  downcast.
- **`ChildOf`** (§7.10, §5): `be.imgn.ecs.ChildOf`, a non-final class annotated
  `@Relation(onTargetDestroyed = DESTROY_SOURCE)` with `@EntityRef public long parent`, compiled by ecs-processor in
  the `ecs` module's own build (below).
- **Build order** (§5): `ecs` already runs the reactor's `ecs-processor` on its main compilation since Milestone 4
  (shipped phases), which verified it and recorded the outcome in
  [processor-on-ecs](../decisions/processor-on-ecs.md). `ChildOf` is compiled the same way, and that record is
  extended to mention it. The generated `$ChildOf$$Component` is contributed like the shipped phase descriptors:
  `@IntoSet`, with its inject factory in `ecs`'s `module-info` `provides` list.
- **Checkstyle hook** (§10.5): `checkstyle.visibility.ignoredAnnotations=be.imgn.ecs.EntityRef` in `ecs`, so
  `ChildOf`'s public field passes `VisibilityModifier` without an override.
- Processor checks (see *Test requirements*); `RelationshipBenchmark`; the exact zero-allocation test extended.

## Non-goals

- Relationship components in templates and spawned rows linked into the index: Milestone 10.
- Remapping `@EntityRef` members when loading a snapshot into a non-empty world: Milestone 12.
- Multi-target relationships of one kind per entity (pairs): not provided (§7.10).
- Preventing cycles: not provided; cascades terminate because each entity is destroyed once, and recursive walks over
  a cycle are the caller's concern.

## Modules

- `ecs-processor`: reads `@EntityRef` (on fields and accessor getters) and `@Relation`
  (`AnnotationReader.enumConstant` for the policy); records the reference flag in the layout and the relationship
  metadata (target column, policy) in descriptors; generates, for relationships, `$store()`/`$storeChanged()` without
  the target field and `$copyInBack`/`$copyInChanged` without it, used only on the write-back path; generates
  `RelationStore` subclasses for relationships; adds the record-time check to the `add(commands, ...)` of every store
  whose component has `@EntityRef` members; resolves `RelationStore<C>` parameters of systems and observers; adds the
  checks below.
- `ecs`: `@EntityRef`, `@Relation`, `OnTargetDestroyed`, `RelationStore`, `ChildOf`; the reverse index, policies and
  worklist in the world's storage; remapping in the flush; the reference and target checks of `world.add` and the
  immediate `Store.add`; `world.relationStore`. POM: the Checkstyle property only (`ecs-processor` is on its processor
  path since Milestone 4); `module-info` gains `ChildOf`'s generated factory.
- `ecs-tests`: end-to-end relationship tests, the exact zero-allocation test extended.
- `ecs-benchmarks`: `RelationshipBenchmark`.
- `ecs-testing`: unchanged.

## API sketch

```java
package be.imgn.ecs;

@Retention(RetentionPolicy.CLASS)
@Target({ElementType.FIELD, ElementType.METHOD})       // a long field, or the getter of a long accessor pair
public @interface EntityRef {}

@Retention(RetentionPolicy.CLASS)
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
public class ChildOf {
    @EntityRef
    public long parent;
}

public interface World {                                 // Milestones 1 to 8, extended
    <C> RelationStore<C> relationStore(Class<C> relationship);   // IAE if not a @Relation; ISE during a tick
}
```

SPI additions (`be.imgn.ecs.spi`, for generated code only):

```java
public abstract class ComponentDescriptor {             // Milestones 1 and 2, plus a second constructor, used by
    protected ComponentDescriptor(Class<?> type, ColumnKind[] columns,   // components with @EntityRef members
                                  boolean[] entityRefs, int relationTarget,
                                  @Nullable OnTargetDestroyed onTargetDestroyed);
    public final boolean entityRef(int column);         // relative to the component's first column; the flush
                                                        // remaps these columns
    public final int relationTarget();                  // the target column; -1 when not a relationship
    public final @Nullable OnTargetDestroyed onTargetDestroyed();   // null when not a relationship
}

public abstract class StoreSupport {                    // Milestones 2, 7 and 8, plus:
    // recording time, called by generated code only when bit 63 is set (handle < 0L), for each @EntityRef cell of
    // the value just copied into the buffer's row: IAE for a provisional handle outside the buffer's accepted range
    public abstract void checkReference(Commands commands, long handle);
    public abstract long firstSource(int componentId, long target);   // the index walk behind RelationStore
    public abstract long nextSource(int componentId, long source);
}
```

The flush, `world.add` and the immediate `Store.add` need no generated code for relationships or references beyond
this: they go through the runtime's `addValue`/`addFrom` paths, which read the descriptor's `entityRef` flags and
`relationTarget()`. The flush remaps the `@EntityRef` cells of each recorded value before its run is applied, links
each applied relationship from its target column, and applies `onTargetDestroyed` when the target is dead.
`world.add(entity, value)` and the immediate `Store.add` copy the value into a row first (Milestone 2's paths), check
its `@EntityRef` cells (provisional: `IllegalArgumentException`) and, for a relationship, its target (provisional or
not alive, `0L` included: `IllegalArgumentException`) before the entity changes, then move the row and link. Target
destruction reads the policies from the descriptors.

Generated: `$C$$Store extends RelationStore<C>` for each relationship component (the other stores of components with
`@EntityRef` members get the same reference checks in their `add(commands, ...)`); descriptors through the second
constructor; for relationships, `$store()`, `$storeChanged()`, `$copyInBack` and `$copyInChanged` without the target.
Sketch for `Targets` (below), with columns `target` (`long`, the target, column 0) and `lockedFor` (`float`),
simplified:

```java
public final class $Targets$$Store extends RelationStore<Targets> {
    @Override
    public void add(Commands commands, long entity, Targets value) {
        requireNonNull(commands, "commands");
        requireNonNull(value, "value");
        checkWritable();
        checkAccess();
        var buffer = support().record(commands, entity, componentId());   // ISE first, unless the owner runs
        int row = buffer.size() - 1;
        var copied = false;
        try {
            $Targets$$Impl.$copyIn(value, buffer, 0, row);                 // complete: target included
            long target = buffer.longs(0)[row];
            if (target < 0L) { support().checkReference(commands, target); }   // one bit test per reference cell
            copied = true;
        } finally {
            if (!copied) { support().unrecord(commands); }
        }
    }

    @Override
    public void add(Commands commands, long entity) {      // likewise add(entity); world.add(entity, Class) in the
        throw new IllegalArgumentException(                 // runtime
                "A relationship is added with a value: " + Targets.class.getName());
    }

    @Override
    public void write(long entity, Targets from) {          // after Milestone 2's checks and lookup
        int[] changed = table.changedStamps(componentId());
        if (changed == null) {
            $Targets$$Impl.$copyInBack(from, table, column, row);           // the target cell is not written
        } else if ($Targets$$Impl.$copyInChanged(from, table, column, row)) {   // nor here
            /* Milestone 7's stamping */
        }
    }
}
```

### As built

Where the code differs from the sketch above ([plan](../plans/milestone-9.md), its processor and runtime notes):

- `World.relationStore(Class)` returns the instance `world.store` returns, typed as `RelationStore<C>`.
- Descriptors of components with references use `ComponentDescriptor`'s second constructor (column kinds, reference
  flags, target column, policy; `-1, null` for a plain reference holder); `StoreSupport` gains `checkReference`,
  `firstSource` and `nextSource`.
- A relationship's `$C$$Impl` has `$copyInBack`, used by `Store.write`; value-less adds of a relationship throw
  `IllegalArgumentException("A relationship is added with a value: …")`, also through `world.add(entity, Class)`.
- `@EntityRef` on a field of a type declaring systems or observers is a compile error.
- `ChildOf` is generated on `ecs`'s compilation, its factory `$$0ChildOf$0$0Component$$Factory` in `provides`, with
  `checkstyle.visibility.ignoredAnnotations=be.imgn.ecs.EntityRef` in `ecs`'s POM.
- A user module exporting a package with hosts or components needs `requires transitive be.imgn.ecs`
  ([processor-on-ecs](../decisions/processor-on-ecs.md)); the module-path test opens its package instead.
- The end-to-end types live in `be.imgn.ecs.tests.relations`; `Squads` and `Transforms` run in groups of their own.

## Usage examples

A user relationship, with data next to its target:

```java
@Component
@Relation                                   // REMOVE: losing the target removes Targets from the hunter
public class Targets {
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
public class Owner {                        // not a relationship: no index, no policy, remapped at flushes
    @EntityRef
    public long owner;
}

@Component
@Relation(onTargetDestroyed = OnTargetDestroyed.NONE)
public class LastAttacker {                 // keeps the dead attacker's handle; isAlive tells
    @EntityRef
    public long attacker;
}

@Component
public interface Holder {                   // an accessor reference: checked and remapped, never indexed
    @EntityRef
    long holder();
    void holder(long holder);
}
```

Other types of the examples and benchmarks:

```java
@Component public interface Leader {}                              // a tag
@Component public class Local { public float x, y; }               // offset from the parent
@Component public class Global { public float x, y; }              // world position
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

- Milestone 1: descriptors and their `LAYOUT` constants, `$C$$Impl` with its value copies and write-backs, entity
  records and generations, `World`, the runtime's bean registration.
- Milestone 2: `Commands`, provisional handles with never-reset sequences, per-flush accepted ranges and the flush's
  mapping, the buffer's per-component value tables (`StoreSupport.record`/`unrecord`), the overwrite rule, typed
  stores, `world.store` and its conversion, failure semantics.
- Milestone 3: aspects (`@Without(ChildOf.class)`), `@Nullable` relationship parameters.
- Milestone 4: interval and no-entity systems, phases, used by the examples and tests; `ecs-processor` on `ecs`'s
  processor path and [processor-on-ecs](../decisions/processor-on-ecs.md).
- Milestone 7: stamps on re-targeting; `$storeChanged()` and `$copyInChanged`, generated here without the target
  field for relationships; `StoreSupport` as extended there.
- Milestone 8: removal and destruction events raised by policies, captured in the same round; the observer guard on
  store calls; `RelationStore` parameters of observers.

## Prerequisites from gaia and inject

Relies on published gaia-processing 0.2.0 (`AnnotationReader.enumConstant(String)`, which needs no enum class on the
processor path, `Diagnostics`, the `source` model) and inject 0.2.0 as in Milestone 1. The Checkstyle hook property
exists in the published parent `2026-12-01`. Missing: none.

## Test requirements

Processor tests (gaia-processing-testing):

- `@Relation` components get a `RelationStore` subclass; `$copyIn` writes the target column, `$store()`,
  `$storeChanged()`, `$copyInBack` and `$copyInChanged` skip it, for a relationship whose other members are fields and
  for one with an accessor data member; buffer recording, the immediate `add` and the descriptor's `copyIn` call
  `$copyIn`, write-backs call `$store()` or `$storeChanged()`, and `write` calls `$copyInBack` or `$copyInChanged`;
  every store of a component with `@EntityRef` members (`Owner`, and `Holder` with an accessor reference, included)
  has the bit-63 test and `checkReference` call in `add(commands, ...)`, inside the copy's `try`; the `@EntityRef` flag
  is in the layout and in the descriptor's constructor arguments; each `onTargetDestroyed` constant, and the default
  when absent, is read through `enumConstant` into the descriptor; output compiles without warnings;
- compile errors: `@EntityRef` on a field that is not `long` or not a component member, on an accessor getter that is
  not `long`, and on a setter; `@Relation` on a class that is not a `@Component`, and on an interface; a `@Relation`
  component with no `@EntityRef` member (a tag included) or with several; a `@Relation` whose `@EntityRef` member is
  an accessor; `RelationStore` raw, with a wildcard, or with a non-component argument; a `RelationStore<C>` parameter
  of a component that is not a relationship; `Store<C>` and `RelationStore<C>` for the same `C` in one system or
  observer.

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
  raises one; an add with an unchanged target keeps the walk order and stamps `changed`; field write-backs, accessor
  writes and `Store.write` leave the target unchanged and write the other members, on tracked and untracked tables;
- a hierarchy created in one buffer (`commands.create()` plus adds) with provisional parents, across several buffers
  of one flush and with `@Flush`; non-relationship `@EntityRef` members remapped too, field and accessor; provisional
  handles rejected outside buffers;
- a provisional handle recorded in tick 1 and kept in a host field, then used in an `@EntityRef` value in tick 2
  after the same buffer has created at least as many handles: `IllegalArgumentException` at recording, nothing left
  in the buffer, the tick fails and the buffers recorded since the last flush are discarded (Milestone 2), what an
  earlier `@Flush` applied staying;
- nested and recursive walks; `nextSource` on a stale or unlinked source throws; `firstSource` with a provisional
  handle throws; `world.relationStore` throws during a tick, from an observer (between ticks and during a tick, as
  in Milestone 8's observer-guard test) and for a class that is not a `@Relation`, and returns the instance
  `world.store` returns;
- observer events caused by policies, in the same round; `@Changed(ChildOf.class)` after re-targeting;
- `ChildOf` from the `ecs` jar works in user code, on the class path and on the module path (its factory provided);
  the `ecs` build passes Checkstyle with `ChildOf` and the hook property.

## Acceptance criteria

### Functional

- `./mvnw verify` passes from a local repository with no `be.imgn.ecs` artifact; all tests above pass; `ChildOf`
  passes Checkstyle with the hook property and no suppression.

### Performance

Harness rules and method names of Milestone 1 (vision §8.5): a single-shape benchmark has `accessor` /
`accessorBaseline` and `field` / `fieldBaseline`, its threshold applies to each shape, and `accessor` / `field` is
reported; both report the ratios to `idiomaticBaseline`. `RelationshipBenchmark` in `ecs-benchmarks` is single-shape,
both shapes: `Local` and `Global` are declared in the benchmark's shape, and `ChildOf` (a relationship's target is a
field) is the same in both. Each shape's baseline implements the same intrusive lists and operations by hand over the
same arrays, with reusable instances of that shape; the idiomatic baseline does the same with direct indexing.
Forests with `Local`, `Global` and `ChildOf`: 100k entities as 100 roots with fan-out 8, and 1M entities as 1,000
roots with fan-out 8.

- `walk`: the `propagate` system above over the whole forest, at 100k and 1M: ≥ 0.90.
- `iterateWithRelation`: the Milestone 1 per-entity benchmark over the 100k and 1M forests with `@Read ChildOf` as
  an extra parameter: ≥ 0.90.
- `reparent`: 1 % of the entities of the 100k forest re-targeted per tick through `Commands`: ≥ 0.80.
- `destroyAndRespawn`: per tick, 10 subtrees of about 100 entities destroyed (`DESTROY_SOURCE` cascades) and as many
  created in one buffer (`commands.create()` plus adds) with provisional parents: ≥ 0.80.
- `destroyWithRemove`: the same with a `REMOVE` relationship, so each source loses the component (a row move):
  ≥ 0.80.
- `destroyBetweenTicks`: `world.destroy(root)` of a 100-entity subtree and its respawn through `World`, between
  ticks: reported.

The Milestone 1 and Milestone 2 gates (`CommandsBenchmark` and `WorldChurnBenchmark` included) still hold with
`ChildOf` registered and unused. Every case's workload allocates exactly 0 bytes over N ticks after warm-up, counted
per thread as Milestone 1's harness does ([benchmark-criteria](../decisions/benchmark-criteria.md)); JMH's `-prof gc`
is not a criterion. The exact zero-allocation test in `ecs-tests` is extended with walks, re-targeting, cascading
destruction, provisional remapping and policy-driven observer events, and still measures exactly 0 bytes over N
ticks.
