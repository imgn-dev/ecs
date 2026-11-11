# The delta and the entity handle are annotated parameters

**Status:** accepted (owner's decision at the vision gate); supersedes [parameter-resolution](parameter-resolution.md);
value parameters added by [provided-values](provided-values.md)

## Context

System and observer parameters are resolved by type. The vision proposed recognizing the delta by its type (`float`)
and the entity handle by its type (`long`), with no annotation. The owner decided at the vision gate that both must
be annotated.

## Alternatives considered

1. Recognition of `float` and `long` by type alone: shortest, but a reader cannot tell what a bare `long` or `float`
   parameter receives, and any later primitive-valued parameter would be ambiguous.
2. A context object (`SystemContext ctx`): one more indirection.
3. **Annotated primitives: `@Delta float` and `@EntityId long`** (chosen by the owner).

## Decision

- `@Component` types are components (`@Nullable` ones optional); `Commands`, `Store<C>`, `Query` and `World` are
  recognized by type.
- The delta is `@Delta float`: the delta given to `tick(float)`, or the interval for an interval system. Observers
  cannot take it.
- The entity handle is `@EntityId long`.
- `@EntityId` is legal only in per-entity systems (it does not make a system per-entity) and in observers. Each
  annotation appears at most once per method, and never together with `@Read`.
- A primitive parameter without one of these annotations, or one of these annotations on another type, is a compile
  error. Interval accumulators are kept in `double` internally.

## Reasons

Signatures say what each parameter is; primitives stay free for future meanings, each with its own annotation.

## Consequences

Slightly longer signatures (`@Delta float delta`, `@EntityId long entity`). The annotations are plain markers with no
runtime cost: the generated code passes the values directly.
