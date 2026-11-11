# Milestone 9: Relationships

## Scope

- **`@EntityRef`** (vision §7.10, §7.3, §4.1): marks a `long` field of any component as an entity reference. The
  descriptor's field layout records the flag per column (and so does the layout hash wherever layouts are hashed).
- **Provisional handles in values** (§7.3 *Provisional handles*): at a flush, before a round applies a recorded add,
  every `@EntityRef` column of the recorded value with bit 63 set is mapped to its real handle through the flush's
  provisional-to-real mapping of Milestone 2 (one bit test per reference value, only for components with `@EntityRef`
  fields); a provisional handle that the flush did not create fails the flush with `IllegalStateException` under the
  failure semantics of §4.3. Outside buffers (`world.add`, `Store.add` between ticks), a provisional handle in an
  `@EntityRef` field throws `IllegalArgumentException`. Flyweight write-backs and `Store.write` do not check it
  (keeping a provisional handle past its flush is invalid, §7.3).
- **`@Relation`** (§7.10): marks a component with exactly one `@EntityRef long` field, its target; other fields are
  ordinary data. `onTargetDestroyed` takes `OnTargetDestroyed.REMOVE` (the default), `DESTROY_SOURCE` or `NONE`. An
  entity has at most one instance of each relationship component.
- **Reverse index** (§7.10): per relationship component, an intrusive doubly linked list through `int[]` arrays indexed
  by entity index: the first source and the target generation the list belongs to, per target; next and previous,
  per source (a sentinel when unlinked). Sources are linked at the head (walks visit the most recently linked first)
  when the relationship is added, unlinked when it is removed or the source destroyed, in O(1); unlinking never
  touches a head whose stored generation differs from the target generation in the source's value, so a stale source
  never edits the list of a recycled index. The arrays grow with the entity records and never allocate in steady state.
- **Target destruction** (§7.10): destroying a target applies the policy to each source of each of its lists, in list
  order and relationship component id order, through a world-owned preallocated worklist (no recursion, so deep
  hierarchies cannot overflow the stack): `REMOVE` removes the relationship from the source, `DESTROY_SOURCE` destroys
  the source (cascading to its own sources), `NONE` keeps the source's stale value. Whatever the policy, the list is
  unlinked. Every removal and destruction a policy causes is part of the same round and raises its observer events
  (Milestone 8). Adding a relationship whose target is not alive throws `IllegalArgumentException` between ticks; at
  a flush (the target may have died earlier in the same flush) the policy applies as if the target had just been
  destroyed (`REMOVE` drops the add, `DESTROY_SOURCE` destroys the source, `NONE` stores the value unlinked).
- **Re-targeting** (§7.10): the target column is never written back by a flyweight or `Store.write`: the generated
  `store`, `storeChanged` and `write` skip it and write the relationship's other fields normally. Re-targeting adds
  the relationship again (`Store.add` through `Commands`, or `World`): the overwrite of Milestone 2 relinks the source
  under the new target, stamps `changed` (Milestone 7) and fires no `@OnAdd` (Milestone 8).
- **`RelationStore<C>`** (§7.10, [typed-stores](../decisions/typed-stores.md)): an abstract `Store<C>` adding
  `firstSource(target)` and `nextSource(source)`, returning `0L` at the end. It walks the index without cursor state,
  so walks nest and recurse. `firstSource` rejects a provisional handle and returns `0L` for a target that is dead or
  whose index was recycled (generation check); `nextSource` throws `IllegalArgumentException` for a source that is
  stale or not linked. The processor generates `$C$$Store extends RelationStore<C>` for relationship components. As a
  system or observer parameter, `RelationStore<C>` writes and `@Read RelationStore<C>` reads (§7.11); a `Store<C>`
  parameter of a relationship component receives the same instance. Between ticks, `world.relationStore(C.class)`
  returns it; like `world.store`, it throws during a tick. During a tick the index is frozen with the structure.
- **`ChildOf`** (§7.10, §5): `be.imgn.ecs.ChildOf`, `@Relation(onTargetDestroyed = DESTROY_SOURCE)` with
  `@EntityRef public long parent`, compiled by ecs-processor in the `ecs` module's own build (below).
- **Build order** (§5): `ecs` already runs the reactor's `ecs-processor` since Milestone 4 (shipped phases), which
  verified and recorded whether that is reliable. `ChildOf` follows the same outcome. If Milestone 4 took the
  fallback, it applies here too: `ecs` carries hand-written `$ChildOf$$Component` and `$ChildOf$$Store`, and
  `ecs-tests` compiles `ChildOf`'s source through ecs-processor and asserts that the generated sources equal them.
  The outcome is recorded in a decision record.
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
  reference flag and the relationship metadata (target column, policy) in descriptors; skips the target column in
  write-back statics and `write`; generates `RelationStore` subclasses; resolves `RelationStore<C>` parameters; adds
  the checks below.
- `ecs`: `@EntityRef`, `@Relation`, `OnTargetDestroyed`, `RelationStore`, `ChildOf`; the reverse index, policies and
  worklist in the world's storage; remapping in the flush; `world.relationStore`. POM: `ecs-processor` (reactor
  version) appended to `annotationProcessorPaths` next to inject-processor, and the Checkstyle property. `ChildOf`'s
  descriptor factory is registered like the runtime's own beans (Milestone 1).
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
    public abstract long firstSource(long target);      // 0L when none
    public abstract long nextSource(long source);       // 0L at the end of the list
}

@Component
@Relation(onTargetDestroyed = OnTargetDestroyed.DESTROY_SOURCE)
public final class ChildOf {
    @EntityRef
    public long parent;
}

public interface World {                                 // Milestone 1, extended
    <C> RelationStore<C> relationStore(Class<C> relationship);   // IllegalArgumentException if not a @Relation
}
```

Generated: `$C$$Store extends RelationStore<C>` for each relationship component; descriptor layouts with the
`@EntityRef` flag per column and, for relationships, the target column and policy.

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

Spawning a hierarchy in one buffer, with provisional handles as values:

```java
public final class Squads {
    private final ChildOf childOf = new ChildOf();

    @Update
    @Interval(10f)
    void spawnSquad(Commands commands, Store<ChildOf> parents, Store<Leader> leaders) {
        long leader = commands.create();
        leaders.add(commands, leader);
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

Between ticks: re-parenting and destroying a subtree.

```java
var childOf = new ChildOf();
childOf.parent = newParent;
world.add(entity, childOf);       // re-targets: relinked under newParent, Global and Local untouched
world.destroy(root);              // DESTROY_SOURCE: the whole tree goes, @OnDestroy observers see each entity
```

## Dependencies

- Milestone 1: descriptors and field layouts, write-back statics, entity records and generations, `World`, the
  runtime's bean registration.
- Milestone 2: `Commands`, provisional handles and the flush's mapping, the overwrite rule, typed stores and
  `world.store`, failure semantics.
- Milestone 3: aspects (`@Without(ChildOf.class)`), `@Nullable` relationship parameters.
- Milestone 4: interval and no-entity systems, phases, used by the examples and tests.
- Milestone 7: stamps on re-targeting; `storeChanged` skipping the target column.
- Milestone 8: removal and destruction events raised by policies, captured in the same round.

## Prerequisites from gaia and inject

Relies on published gaia-processing 0.1.2 (`AnnotationReader.enumConstant(String)`, which needs no enum class on the
processor path, `Diagnostics`, the `source` model) and inject 0.1.1 as in Milestone 1. The Checkstyle hook property
exists in the published parent `2026-11-01`. Missing: none.

## Test requirements

Processor tests (gaia-processing-testing):

- `@Relation` components get a `RelationStore` subclass; write-back statics and `write` skip the target column; the
  `@EntityRef` flag is in the layout; output compiles without warnings;
- compile errors: `@EntityRef` on a field that is not `long` or not a component field; `@Relation` on a class that
  is not a `@Component`; a `@Relation` component with no `@EntityRef` field (a tag included) or with several;
  `RelationStore<C>` parameter of a component that is not a relationship.

Runtime unit tests (`ecs`): link, unlink and relink in O(1) for heads, middles and tails; head generation checks
after index recycling and with stale sources; growth of the index arrays; the worklist on a 100k-deep chain.

End-to-end tests (`ecs-tests`):

- each policy on target destruction, between ticks and at a flush, with cascades over several levels; the list is
  unlinked under `NONE`; a recycled target index has no sources; adding with a dead target (exception between
  ticks, policy at a flush);
- re-targeting through `Commands` and `World`; flyweight write-backs and `Store.write` leave the target unchanged;
- a hierarchy spawned in one buffer with provisional parents, across several buffers of one flush and with
  `@Flush`; a provisional handle kept past its flush fails the next flush; provisional handles rejected outside
  buffers; non-relationship `@EntityRef` fields remapped too;
- nested and recursive walks; `nextSource` on a stale or unlinked source throws; `world.relationStore` throws during
  a tick;
- observer events caused by policies, in the same round; `@Changed(ChildOf.class)` after re-targeting;
- `ChildOf` from the `ecs` jar works in user code; the build-order verification (or the fallback's source check).

## Acceptance criteria

### Functional

- `./mvnw verify` passes from a local repository with no `be.imgn.ecs` artifact; all tests above pass; `ChildOf`
  passes Checkstyle with the hook property and no suppression.

### Performance

`RelationshipBenchmark` in `ecs-benchmarks`; the flyweight-structured baseline implements the same intrusive lists
and operations by hand over the same arrays, the idiomatic baseline without flyweights. Forests of 100k entities
(100 roots, fan-out 8) with `Local`, `Global` and `ChildOf`:

- `walk`: the `propagate` system above over the whole forest: ≥ 0.90 of the flyweight baseline.
- `iterateWithRelation`: the Milestone 1 per-entity benchmark at 100k and 1M entities with `@Read ChildOf` as an
  extra parameter: ≥ 0.90.
- `reparent`: 1 % of the entities re-targeted per tick through `Commands`: ≥ 0.80.
- `destroyAndRespawn`: per tick, 10 subtrees of about 100 entities destroyed (`DESTROY_SOURCE` cascades) and as many
  spawned in one buffer with provisional parents: ≥ 0.80.

The ratio to the idiomatic baseline is reported for each case. `gc.alloc.rate.norm` < 0.01 B/op per tick in steady
state for every case. The exact zero-allocation test in `ecs-tests` is extended with walks, re-targeting, cascading
destruction, provisional remapping and policy-driven observer events, and still measures zero bytes over N ticks.
