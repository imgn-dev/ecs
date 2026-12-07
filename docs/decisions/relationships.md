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

## Implementation (Milestone 9 and later)

- **Declaration:** `@EntityRef` goes on a `long` field or on the getter of a `long` accessor pair; a relationship's
  target is a non-final `long` field (an accessor target, or `@Relation` on an interface, is a compile error).
  `@EntityRef` on a field of a type declaring systems or observers is a compile error. The `LAYOUT` line of a
  reference member ends with ` ref`, and the descriptor's second constructor carries the reference flags, the
  target's column and the policy.
- **Writes leave the target alone:** `$store`, `$storeChanged`, `$copyInChanged` and `$copyInBack` (used by
  `Store.write`) skip it; `$copyIn` copies the whole value on an add.
- **Reverse index:** `Relations` is created on the first link of any relationship, so a destroy in a world where none
  was linked costs one null check. Its arrays are sized from the entity records' capacity and regrown at a later
  link; `next` holds `0` for unlinked and `-1` for the last source; heads carry the target's generation.
- **Checks:** immediate adds check references and the target on the copied row inside the existing rollback;
  recorded values check provisional handles on the buffer's row after the copy. A dead target is never linked.
- **Flush remapping** runs inside each run once its operand has resolved and is alive; a creation run resolves every
  reference but those naming its own new entity before creating it, then those right after, so a self-reference
  works and an unresolvable handle changes nothing. A run holding a relationship add with a dead target applies one
  operation at a time, so its policy acts at that add.
- **Destruction** drains a first-in-first-out worklist deduplicated by index marks (bounded by the records'
  capacity): for each target, relationships in id order, each list taken whole; `REMOVE` goes through the hooked
  removal, so observers capture it.
- **`ChildOf`** is generated on `ecs`'s own compilation ([processor-on-ecs](processor-on-ecs.md)).
- **Snapshots** (Milestone 12) keep each target's walk order: they end with a link order, linked first on load.
