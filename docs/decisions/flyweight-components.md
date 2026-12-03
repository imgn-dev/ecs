# Plain component classes, accessed through flyweights

**Status:** the owner chose "the more performant model": flyweights or accessor interfaces, decided by a benchmark
spike at the start of Milestone 1 (vision §10.1). **Amended by [component-shapes](component-shapes.md):** fields remain
supported and keep this mechanism; components may also be interfaces or abstract classes with accessors, and need
only not be final.

## Context

The owner wants components to be plain user classes, and storage to be primitive arrays. A plain class's fields
cannot be redirected to arrays: a system method that takes a `Position` needs a `Position` instance.

## Alternatives considered

1. **Store the objects themselves** (arrays of `Position`). No copy, but not cache-friendly (see
   [archetype-soa-storage](archetype-soa-storage.md)).
2. **Components as accessor interfaces** (`float x(); void x(float v);`), implemented by generated cursors over the
   columns. No copy and a chance of C2 vectorization once inlined, but components are no longer plain classes.
3. **Records**, immutable, constructed per entity: allocates per entity per tick unless escape analysis removes it,
   which the hot path cannot rely on.
4. **Flyweights allocated per run** (a local instance in the generated `run`): escape analysis could scalar-replace
   them when the user method is inlined, but when it is not, each run allocates, which breaks zero allocation.
5. **Flyweights as fields of the generated system** (chosen): one instance per component parameter (per worker),
   loaded from the row before the call and written back after it.

## Decision

Components are classes annotated `@Component` with non-private, non-final instance fields of primitive, enum or
reference types (parameterized ones such as `List<Item>` included), extend `Object` directly and have an accessible
no-argument constructor (both settled by the owner at the Phase 2 milestones gate). The generated descriptor in the
component's package copies between a row and an instance with static methods. Parameters marked `@Read` are not written
back. Other parameters are written back unconditionally for untracked components, and compared bit by bit (stamping the
row on a difference) for tracked ones. Records and classes without instance fields are allowed as tags only.

[component-shapes](component-shapes.md) amends these rules: fields may have any visibility, supertypes other than
`Object` are allowed, a non-private constructor suffices, records are not components (not even as tags), and the
static copy methods are replaced by the generated `$C$$Impl`. The mechanism for fields described here stands.

## Reasons

- Keeps the owner's model: plain classes, mutable by default, direct field access in system code.
- The copies hit a line that stays in L1; the main-memory traffic is the SoA traffic.
- Unconditional write-back for untracked components keeps the loop branch-free; the comparison is paid only where
  change detection needs it.

## Consequences

- Every field of every parameter costs a store and a load, used or not; small components are recommended.
- The object stores prevent C2 from vectorizing the loop, while an idiomatic hand-written SoA loop may vectorize; the
  gap grows with SIMD width. Benchmarks report it against both baselines (see
  [benchmark-criteria](benchmark-criteria.md)), so the owner can revisit alternative 2 with numbers.
- A flyweight is valid only during the call; a system that keeps a reference sees it overwritten. Documented.
