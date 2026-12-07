# Relationships

Entities refer to one another: a sword has an owner, a hunter a prey, a soldier its squad. A `long` handle in a
component is enough to point at another entity, but not to answer the reverse question, *who points at this one?*,
nor to clean up when the target dies. Relationships do both: the engine keeps the reverse index from each target to
the entities pointing at it, its sources, and applies a policy to the sources when the target is destroyed.

## Entity references

A `long` member marked [`@EntityRef`](api:be.imgn.ecs.EntityRef) holds an entity handle, as a field or as the getter
of an accessor pair:

```java
@Component
public class Owner {
    @EntityRef
    public long owner;
}
```

The engine checks and remaps references, nothing more. A value recorded into `Commands` may name an entity created
by the same flush through its provisional handle, which the flush replaces by the real handle. The immediate calls
between ticks, `world.add` and `store.add(entity, value)`, reject any provisional handle with
`IllegalArgumentException`. A plain reference is never followed nor cleared: the entity it names may die, and
`world.isAlive` tells.

## Declaring a relationship

A component marked [`@Relation`](api:be.imgn.ecs.Relation) is a relationship: its one `@EntityRef` member, a
non-final `long` field, is its target. The other members are ordinary data, of either shape:

```java
@Component
@Relation
public class Targets {
    @EntityRef
    public long target;

    public float since;
}
```

An entity holds at most one instance of each relationship, so it has one target per relationship component. The
target must be a field, which the engine writes when it remaps a provisional handle; an accessor's setter could change
it behind the index's back, so a relationship is a class:

```java invalid
@Component
@Relation
public interface Follows {
    @EntityRef
    long leader();

    void leader(long leader);
}
```

```text
A relationship's target is a long field, which the runtime writes, so a relationship is a class, and Follows is an interface
```

A relationship is added with a value, which carries its target; a value-less add throws
`IllegalArgumentException`. Adding it again to an entity that holds it re-targets the entity, moving it to the new
target's list, and is a change, not an addition. The target is never written back: system write-backs and
`Store.write` copy every member but the target, so a system cannot re-target an entity behind the index's back.

## Hierarchies

The engine ships one relationship, [`ChildOf`](api:be.imgn.ecs.ChildOf), for parents and children. A child is added
with a value naming its parent, and in a buffer the parent may be provisional, created in the same flush:

```java
@Muster
@Flush
void recruit(Commands commands, Store<Leader> leaders, Store<Squad> squads, RelationStore<ChildOf> children) {
    if (recruited) {
        return;
    }
    recruited = true;
    long leader = commands.create();
    leaders.add(commands, leader);
    squads.add(commands, leader, squad);
    childOf.parent = leader;
    for (int i = 0; i < 3; i++) {
        children.add(commands, commands.create(), childOf);
    }
}
```

`children` is a writable `RelationStore<ChildOf>`, which adds like any store. `recruit` is a `@Flush` system, so the
squad exists for the systems after it in the same tick, `count` below included.

Every world registers `ChildOf`, which costs nothing until a child is added.

## Walking sources

A relationship's store, [`RelationStore<C>`](api:be.imgn.ecs.RelationStore), walks the sources of a target, most
recently linked first. It is a system or observer parameter, `@Read` to only read, and between ticks
`world.relationStore(C.class)`:

```java
@Muster
@With(Leader.class)
void count(Squad squad, @EntityId long leader, @Read RelationStore<ChildOf> children) {
    int members = 0;
    for (long child = children.firstSource(leader); child != 0L; child = children.nextSource(child)) {
        members++;
    }
    squad.members(members);
}
```

A walk keeps no state but the handle in hand, so walks nest and recurse without allocating:

```java
static int descendants(RelationStore<ChildOf> children, long entity) {
    int count = 0;
    for (long child = children.firstSource(entity); child != 0L; child = children.nextSource(child)) {
        count += 1 + descendants(children, child);
    }
    return count;
}
```

`firstSource` returns `0L` when the target has no source; `nextSource` throws `IllegalArgumentException` for an
entity no longer in a list. During a tick the index is frozen with the structure, so a walk never sees a list change
under it.

## When a target is destroyed

When a target is destroyed, its list is unlinked and each source follows the relationship's
[`onTargetDestroyed`](api:be.imgn.ecs.OnTargetDestroyed) policy:

- `REMOVE`, the default: the source loses the relationship and lives on, as a hunter loses `Targets` when its prey
  dies.
- `DESTROY_SOURCE`: the source is destroyed too, and its own sources in turn. `ChildOf` uses it, so destroying a
  parent destroys its whole subtree, each entity once.
- `NONE`: the source keeps the relationship, its target a dead handle, unlinked from any list.

Every removal and destruction a policy causes belongs to the round of the destruction and raises its
[observer](observers.md#adds-and-removes) events. A destroy where no relationship was ever linked costs one check.

The same policies apply when a relationship is added in a buffer with a target that died earlier in the same flush.
Between ticks, adding a relationship whose target is provisional, `0L` or dead throws `IllegalArgumentException` and
changes nothing. A [snapshot](serialization.md#what-is-written) keeps relationships and their walk order.
