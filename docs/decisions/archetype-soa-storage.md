# Archetype tables with SoA primitive columns

**Status:** accepted (Phase 1, vision); wording in properties and views per
 [accessor-components](accessor-components.md)

## Context

Speed after the first `tick` is the overriding priority. Per-entity systems dominate a game loop: for each entity of
a set, they read and write a few properties of a few components. The storage must make that a cache-friendly scan.

## Alternatives considered

1. **Arrays of component objects** (one `Position[]` per archetype or per component). Simple and plain-class
   friendly, but each component costs an object header and a pointer chase, and locality depends on the GC's copying
   order.
2. **Sparse sets** (one dense array per component, plus a sparse index). Cheap structural changes, but every
   multi-component iteration indirects through the sparse index of all but one component.
3. **Fixed-size chunks per archetype** (Unity DOTS style). Good for very large worlds and allocation-free growth, but
   more complex loops (two levels) and per-chunk bookkeeping.
4. **Archetype tables with one primitive array per component property** (chosen).

## Decision

Entities with the same component set share a table. A table holds one column per property of each data component: a
primitive array for primitive properties, a typed reference array for reference properties. Tags have no column. Rows
are dense (swap-remove). Entity records (generation, table, row) are parallel `int[]` arrays indexed by entity index.
Moves between tables copy one element per shared column with `System.arraycopy`. Transitions are cached per table. Each
generated system keeps the list of tables matching its aspect, updated only when a table is created.

## Reasons

- Linear scans over primitive arrays use every fetched byte and stream well through the prefetcher.
- Column lookups happen once per table, so the inner loop is pure array indexing the JIT can optimize.
- `System.arraycopy` on `Object`-typed array references moves rows without per-type dispatch.
- One level of looping (table, row) is simpler to generate and to split for parallelism than chunks.

## Consequences

- Structural changes cost a row move (one copy per column): cheaper than a lookup-heavy iteration, but not free.
  Deferred commands batch them (see [deferred-commands](deferred-commands.md)).
- Many distinct component combinations fragment entities across many small tables; benchmarks track fragmentation.
- Arrays grow by doubling and keep their capacity, so steady state allocates nothing.
