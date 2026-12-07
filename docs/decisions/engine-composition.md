# Engine composition: an ordered build, an identity built set, a layout hash

**Status:** accepted (Milestone 13; the owner delegated every decision on 2026-12-07)

## Context

An engine is composed from every contribution on the path: modules compiled separately, hosts excluded by inject
conditions or by `EngineConfig` filters, several engines in one JVM. Milestone 13 had to say in which order engine
build checks and creates things, how a contribution learns which of its members to build, how a system compiled
against an older component is caught, and how several engines are kept from sharing state.

## Alternatives considered

- **Create first, check after**: simpler, but a failed build would already have created hosts and registered queries
  with the `World` singleton, which outlives the failed engine.
- **A layout hash over a canonical form computed at run time** by reflection: it would load and reflect every
  component at engine build and could disagree with what the processor saw.
- **Filters applied inside generated code** (each contribution reading `EngineConfig`): every contribution would
  repeat the rules, and hand-written SPI code could ignore them silently.

## Decision

- **Engine build runs in eight steps, in this order**, all before any member is created except creation itself:
  1. contributions sorted by `hostType().getName()`, then the host filter; an excluded contribution is asked nothing
     else, so its host is never constructed (its dependencies must still be bound);
  2. Milestone 4's phase checks over every system of every included contribution;
  3. the built set: a grouped system whose `groupType()` passes the group filter, a standalone system or an observer
     whose host passed;
  4. the layout check, for each built member's `LayoutUse`s;
  5. Milestone 6's value checks, over built members only;
  6. the order (`Schedule`) and the required groups, from the infos of `members()`: every system of an included host
     counts for host presence and constraint checks, only built systems become nodes, a target on an excluded host has
     no effect;
  7. creation: `create(context)` and `observers(context)`, with `context.builds(info)` answering from the built set;
  8. the graph nodes, from the created systems.
- **The built set is an identity set** of the very `MemberInfo` instances `members()` returned. Generated
  contributions build each member under `if (context.builds(infoN))`, resolve its ids, buffer, stores, queries and
  value slots there, and construct the host lazily, at most once.
- **The engine checks what was created**: every returned system or observer must be in the built set and every built
  member must be returned, so hand-written SPI code that ignores `builds` fails engine build naming its contribution.
- **The layout hash** is 64-bit FNV-1a over `relation\n` or `component\n` followed by the component's `LAYOUT` string
  (shape, name, kind, ` ref` flag and type per column, in layout order). Serialization flags are not in it: they do
  not change generated system or observer code. Each descriptor has a `LAYOUT_HASH` constant and `layoutHash()`;
  each contribution lists the hash it was compiled against per member and component (`LayoutUse`). A mismatch, or a
  component with no descriptor on the path, fails engine build naming the member, both hashes, the origin (`module X`,
  the code source location, or an unknown location) and what to recompile. A component compiled before this milestone
  has no `layoutHash()`: engine build fails with the same kind of message, never an `AbstractMethodError`.
- **`SystemContribution.hostType()`, `members()` and `layouts()`, and `ComponentDescriptor.layoutHash()`, are
  abstract**: there is one engine path. A system whose group is not accessible from its host's package records its
  group type by name (`withGroupTypeFrom(ClassLoader)`), so this milestone adds no compile error.
- **No shared mutable static state.** An ArchUnit rule (`StaticStateTest`, importing `ecs`'s classes by path) requires
  every static field of `be.imgn.ecs..` to be a `final` constant of an immutable type (a primitive, `String`, an enum,
  `Class` or `VarHandle`) or an allow-listed entry with its reason: the `ApiAccess` bridges and their caches, immutable
  values (`EngineConfig.DEFAULTS`, `SystemAccess.DEFAULT`, the snapshot kind codes and enum positions, the generated
  `ChildOf` descriptor's serialized columns), empty arrays and stateless comparators. A second test checks that every
  allow-listed field still exists.
- **Conditions use inject's system properties**, since inject has no per-injector properties (see Consequences):
  engines that differ inside one JVM are composed with `EngineConfig` filters, and condition tests hold JUnit's
  `@ResourceLock(SYSTEM_PROPERTIES)`.

## Reasons

Checking before creating means a failed build leaves nothing behind in the world. The identity set lets the engine
verify a contribution's answers exactly, so the filter rules live in one place. The `LAYOUT` string is already the
published layout the processor and the runtime agree on; hashing it costs nothing at run time and needs no
reflection.

## Consequences

- Engine build costs about 93 ms for 100 hosts of 3 systems (79 ms with filters) and allocates about 1 MB
  ([results](../benchmarks/milestone-11-13.md)); no tick path changes.
- Hand-written contributions (tests, benchmarks) list their member infos up front and return those very instances.
- **Open inject request**, for the next inject release: per-injector condition properties,
  `Injector.Builder.property(String name, String value)` and `properties(Map<String, String>)`, consulted before
  system properties, with `TestEngine.Builder.property(...)` delegating to it. Until then, the workaround above.
