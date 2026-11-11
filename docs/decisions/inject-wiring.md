# The engine is assembled by inject from generated contributions

**Status:** accepted (Phase 1, vision)

## Context

Classes that define systems are managed by inject; the engine must find every system and component without
reflection, across separately compiled modules, before the first tick.

## Alternatives considered

1. A separate `ServiceLoader` registry of ecs's own, plus inject for hosts: two discovery mechanisms, two
   module-path registrations.
2. The user lists host classes when building the engine: explicit, but defeats discovery and modularity.
3. **Generated inject contributions** (chosen).

## Decision

- For each host class, ecs-processor generates `$Host$$Systems`: an `@Inject` constructor taking a `Provider`
  of the host, `@IntoSet(SystemContribution.class)`, the host's conditioning annotations, and a factory method
  creating the host's system and observer classes with `new`. The factory method obtains the host once, when the
  first of its members passes the `EngineConfig` filters, so a host whose members are all filtered out is never
  created (its dependencies must still be bound: inject checks every binding at injector creation). Adopted by the
  owner at the Phase 2 milestones gate. For each component, a descriptor contributed with `@IntoSet`.
- The `ecs` runtime declares `World` and `Engine` as `@Singleton` beans with `@Inject` constructors (the engine
  implementation `@ExposeAs(Engine.class)`), so the engine's `@PreDestroy` stops its workers when the injector
  closes; a `@Provides` method would not get `@PreDestroy`. `World` depends only on the component descriptors and
  `EngineConfig`, so hosts may inject it; hosts needing `Engine` inject `Provider<Engine>`.
- `EngineConfig` and both sets have `@Provides @Default` providers (the sets empty), which inject binds only when no
  other binding claims the key, so an application with no systems still builds.
- inject-processor processes the generated classes in a later round of the same compilation.

## Reasons

One discovery mechanism, already module-path ready; hosts get all of inject (scopes, conditions, overrides in tests);
wiring cost is paid once at injector creation.

## Consequences

- Users put both `ecs-processor` and `inject-processor` on the processor path, and compile with
  `-Xlint:all,-processing` if they use `-Werror` (neither processor claims annotations).
- A host intercepted by inject would allocate per call; the processor rejects intercepting annotations on system
  methods and on their classes.
- Milestone 1's end-to-end test verifies the inject behaviours relied on (generated classes processed, default factory
  for hosts, `@Default` empty sets beside contributions).
