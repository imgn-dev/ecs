# System parameters are resolved by type

**Status:** superseded by [parameter-annotations](parameter-annotations.md) (owner's decision at the vision gate)

## Context

"Its parameters declare what it needs: usually components, sometimes other things such as the time delta."

## Alternatives considered

1. An annotation on every non-component parameter (`@Delta float dt`, `@Self long e`): explicit but noisy.
2. Context objects (`SystemContext ctx` with `ctx.delta()`, `ctx.entity()`): one more indirection, and a mutable
   cursor to understand.
3. **Resolution by type** (chosen).

## Decision

`@Component` types are components (`@Nullable` ones optional); `float` is the delta; `long` is the entity handle;
`Commands`, `Store<C>`, `Query` and `World` are what they say (see [typed-stores](typed-stores.md)). Any other
parameter type is a compile error. The delta is a `float` because game math is in `float`; interval accumulators are
kept in `double` internally.

## Reasons

The shortest signatures, all checked at compile time, with no ambiguity: no other primitive has a meaning.

## Consequences

- Introducing another primitive-valued parameter later (a tick number, say) would need an annotation for it.
- Users who want `double` deltas convert in their code; revisit at the gate if that matters.
