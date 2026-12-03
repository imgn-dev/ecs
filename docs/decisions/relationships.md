# Relationships are components with one entity-reference target

**Status:** accepted (Phase 1, vision). Amended by [component-shapes](component-shapes.md).

## Context

Entities need relationships (hierarchies, targets, ownership) with cleanup when a target is destroyed and queries
from target to sources, without allocation under churn.

## Alternatives considered

1. flecs-style pairs (a relation id combined with a target id as a component): many-to-many, but every distinct
   target fragments archetypes into separate tables.
2. A reverse index of growable `int` arrays per target: allocates under churn.
3. **One `@EntityRef` field in a `@Relation` component, with an intrusive reverse list** (chosen).

## Decision

- A `@Relation` component has exactly one `@EntityRef long` target field; an entity has at most one instance. The
  target cannot be an accessor: an accessor setter would write the column directly and bypass the index.
- The world keeps, per relationship component, an intrusive doubly linked list through per-entity `int[]` arrays
  (first source per target, next/previous per source).
- Policies on target destruction: `REMOVE`, `DESTROY_SOURCE`, `NONE`; whatever the policy, the target's list is
  unlinked, and `firstSource` checks the target's generation, so recycled indices never inherit sources.
- `RelationStore<C>` walks sources with `firstSource(target)`/`nextSource(source)` returning `long`s, re-entrant and
  allocation-free.
- The target field is never written back after a system call nor by `Store.write`; re-targeting is structural.
- Removing a stale source never touches the list of a recycled target index: list heads carry the target's
  generation (details in the milestone that delivers relationships).
- `ChildOf` ships with `ecs`.

## Reasons

Relationships stay ordinary components in ordinary tables; O(1) index updates; nested and recursive walks.

## Consequences

No multi-target relations of one kind per entity; users needing several targets use several relationship components
or their own data.
