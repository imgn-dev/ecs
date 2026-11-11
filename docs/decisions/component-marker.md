# Components carry a @Component marker

**Status:** accepted (Phase 1, vision); the marked type is an interface of accessors
([accessor-components](accessor-components.md))

## Context

Each component needs generated code (layout, load/store, codec) in its own package, so that it can reach
package-private fields. A system may use a component compiled in another module, where its package cannot be
generated into (a split package on the module path).

## Alternatives considered

1. Discover components from system parameter types: fails for components compiled elsewhere.
2. Generate the descriptor next to the system: cannot reach non-public fields, and duplicates code per using module.
3. **A marker annotation** (chosen).

## Decision

Component classes are annotated `@Component`. The processor of the component's own compilation generates its
descriptor and contributes it to inject (`@IntoSet`), so it is known at engine build even if no system uses it.

## Reasons

The marker is the only way to generate once, in the right module, while keeping the class otherwise plain. It also
lets the processor validate fields at the declaration.

## Consequences

A system parameter whose type is not a `@Component` is a compile error unless it is one of the special parameter
types. `@Component` also carries options (`serialized`).
