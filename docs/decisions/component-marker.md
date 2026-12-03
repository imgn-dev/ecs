# Components carry a @Component marker

**Status:** accepted (Phase 1, vision). Amended by [component-shapes](component-shapes.md).

## Context

Each component needs generated code (layout, value copy, codec, the `$C$$Impl` subclass) in its own package, so that
it can reach package-private members, and in its own module, so that `privateLookupIn` reaches private fields without
`opens`. A system may use a component compiled in another module, where its package cannot be generated into (a split
package on the module path).

## Alternatives considered

1. Discover components from system parameter types: fails for components compiled elsewhere.
2. Generate the descriptor next to the system: cannot reach non-public members, and duplicates code per using module.
3. **A marker annotation** (chosen).

## Decision

Component types (any class or interface that is not `final`, [component-shapes](component-shapes.md)) are annotated
`@Component`. The processor of the component's own compilation generates its descriptor and `$C$$Impl`, and
contributes the descriptor to inject (`@IntoSet`), so it is known at engine build even if no system uses it.

## Reasons

The marker is the only way to generate once, in the right module, while keeping the type otherwise as the user wrote
it. It also lets the processor validate the type and its members at the declaration.

## Consequences

A system parameter whose type is not a `@Component` is a compile error unless it is one of the special parameter
types. `@Component` also carries options (`serialized`).
