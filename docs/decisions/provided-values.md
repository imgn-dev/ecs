# Systems provide values to later systems, without boxing

**Status:** accepted (owner's decision at the vision gate)

## Context

The owner wants a system to provide a value, such as `@RenderAlpha float renderAlpha`, that later systems take as a
parameter with the same annotation, without boxing (no `Provider<Float>`). The delta stays a `tick` argument.

## Alternatives considered

1. Shared services injected into hosts: invisible to the scheduler, so parallel groups race and the order is manual.
2. `Provider<Float>` or a generic `Value<T>`: boxes primitives on every provision.
3. A generated holder class per value annotation: works, but adds a generated type per value for no gain over a
   handful of runtime classes.
4. **Value annotations with a declared type, stored in final slot classes per primitive kind** (chosen).

## Decision

- `@ValueAnnotation(T.class)` marks a value annotation (methods and parameters), `T` primitive or a non-generic
  reference type other than the parameter types ecs resolves itself; not `SOURCE`-retained. The processor generates a
  descriptor per value annotation (kind and type by binary name); generated systems record the types they were
  compiled against, and engine build rejects a mismatch.
- A provider is a no-entity system (grouped, in any phase, or standalone) annotated with the value annotation and
  returning exactly `T`. One provider per value per engine, checked at engine build, so alternative providers under
  mutually exclusive inject conditions work; two unconditional providers in one compilation are a compile error. The
  processor rejects value annotations on anything but no-entity systems, non-void systems that provide nothing, and
  providers taking their own value.
- Systems and observers take `@V T` parameters (exactly `T`), read once per run (per batch for observers). A
  consumer without a provider in the engine fails engine build.
- Within a group, the provider is implicitly ordered before every consumer; a consumer in an earlier phase than its
  provider is a cycle. Elsewhere, consumers read the value most recently provided. Provider and consumers access a
  resource keyed by the value annotation, so the graph orders them in parallel groups; this implicit access does not
  lift a provider's exclusivity as a no-entity system.
- The slot holds the type's default until the first provision; a non-`@Nullable` reference consumer running before it
  throws `IllegalStateException` (one check per run). A provider may return `@Nullable T`; every consumer must
  then be `@Nullable`, checked at engine build.
- Each value's descriptor (a `@Singleton` bean) holds its slot, created at engine build; they are final classes of
  `be.imgn.ecs.spi`: `FloatValue`, `IntValue` and the other primitive kinds, and `ObjectValue<T>`. Generated systems
  receive them at construction; a provision is a field store, a read a field load.
- Values are transient: they persist until the next provision, and are not change-tracked, observed or serialized.

## Reasons

Data flows between systems with the order derived for the user, at the cost of one field access per run, with no
boxing and monomorphic access.

## Consequences

Values are found by annotation at engine build, not visible at the call site; engine-build errors name the provider
and the consumers.

## Implementation (Milestone 6)

- **Value uses** are listed by each contribution's `values()` as `ValueUse(host, method, value, kind, type,
  provides, nullable)` strings, keyed by (host, method): the engine checks them before any factory runs, and never
  loads a class of an absent module. Types are compared as strings: binary names, primitive names, and a component
  binary name plus `[]` per array dimension.
- **Engine-build checks** live in the internal `Values`, over uses sorted by (host, method, value, provides), in this
  order: two descriptors for one value, a use with no descriptor, a kind or type mismatch, two providers, then every
  missing provider before any nullness mismatch (a `@Nullable` provider with a non-`@Nullable` consumer). A use naming
  a system its contribution did not create fails too.
- **The empty `Set<ValueDescriptor>`** is a `@Provides @Default` binding, its factory listed in `ecs`'s `provides`.
- **Generated code:** one slot cast per value per contribution, resolved lazily by the first built member that uses
  it (Milestone 13). A consumer reads its slots after the interval check and before `Queries.begin`, with one
  constant-message `IllegalStateException` check per run for a non-`@Nullable` reference, naming the value by its
  binary name. An observer (Milestone 8) reads its values before `begin()`, so a failed check leaves no batch begun.
- **Processor checks** beyond the milestone's list: a value annotation read from a class file needs its `$V$$Value`
  beside it; `T` is rejected when its erasure differs from the type itself (an inner class of a generic class
  included); two providers of one value in one host are an error whatever the host's conditions. A conditional
  provider is one whose host carries an annotation meta-annotated with inject's `ConditioningAnnotation`, read by
  binary name. A value annotation whose `T` another processor generates waits for it (gaia defers the element).
