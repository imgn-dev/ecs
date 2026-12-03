# Entity handles are longs: 32-bit index, 31-bit generation

**Status:** accepted (Phase 1, vision)

## Context

Entities need a handle that can be stored in components and passed around without allocation, that detects use after
destruction even when the index is recycled, and that leaves room to mark provisional handles created in command
buffers.

## Alternatives considered

1. An `Entity` object: allocation, or a reused cursor whose identity confuses users.
2. An `int` with packed generation bits (for example 24 + 8): the generation wraps quickly (stale handles pass the
   check) and the index space is limited.
3. A `long` with a full 32-bit generation: a generation past 2^31 sets bit 63, colliding with the provisional marker,
   and wrapping lets stale handles pass after 2^32 reuses.
4. **A `long` with a 31-bit generation and retired indices** (chosen).

## Decision

A handle is `(generation << 32) | index`, with `0 <= generation < 2^31`, so bit 63 is never set on a real handle (it
marks provisional handles, see [deferred-commands](deferred-commands.md)). Generations live in an `int[]` indexed by
index; destroying an entity increments it. An index whose generation would pass 2^31 − 1 is retired, never recycled,
so a stale handle can never match a live entity. Index 0 generation 0 is never issued, so `0L` means "no entity".

## Reasons

No allocation, no boxing, no wrap-around ever, a one-bit provisional test, and room for 2^31 live entities.

## Consequences

A spawn/destroy hot spot retires an index after 2^31 reuses, a negligible leak (a few ints of records per retired
index). Relationship targets and other entity references are `long`s; serialization remaps them on load.
