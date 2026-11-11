# No preview or incubator JDK features

**Status:** accepted (Phase 1, vision)

## Context

The Vector API would vectorize loops; it is an incubator module in Java 25. Value classes (Valhalla) would make
plain components flat in arrays, but they are not part of Java 25 at all, not even as a preview. The owner forbids
preview and incubator features without justification and approval.

## Alternatives considered

1. The Vector API in generated loops: explicit SIMD, but incubator.
2. Valhalla early-access builds: not Java 25.
3. **Neither** (chosen).

## Decision

No preview or incubator feature is used. Storage reaches flat layouts through SoA columns.

## Reasons

The SoA design reaches the main benefit of flat layouts without them, and the owner's rule.

## Consequences

Without value classes, plain component classes would have to be copied into flyweights, whose loops do not vectorize;
components are therefore interfaces of accessors ([accessor-components](accessor-components.md)). If value classes
ship in a later Java release, plain classes can be revisited.
