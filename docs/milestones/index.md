# Milestones

Work packages in order; each document holds scope, non-goals, modules, API sketch, usage examples, dependencies,
prerequisites from gaia/inject, test requirements and acceptance criteria. The design they implement is the approved
[vision](../vision.md).

| # | Milestone | Required features delivered (brief's list) | Also delivers |
|---|---|---|---|
| 1 | [Thin end-to-end slice](milestone-1.md) | cache-friendly storage; dependency injection; low allocation (harness and exact zero-allocation test) | component-model spike (§10.1), JMH harness and baselines, `@Component` interfaces and views, `World`/`Engine` beans, per-entity systems, groups, `tick` |
| 2 | [Structural changes, stores and tags](milestone-2.md) | safe structural changes; tag components | `Commands`, typed `Store<C>`, provisional handles, `@Flush`, frozen structure, failure semantics |
| 3 | [Aspects and queries](milestone-3.md) | aspect definitions; querying | `@Nullable` components, `Query` parameters, `world.query`, cursor pools |
| 4 | [System kinds, ordering and phases](milestone-4.md) | several system types; scheduling and ordering | no-entity and interval systems, `@Before`/`@After`, phases, shipped `@Update`/`@Render` lifecycle |
| 5 | [Handles, activation and standalone systems](milestone-5.md) | systems activated and deactivated at runtime | `SystemHandle<H>`, `HostHandle<H>`, `bean()`, a system's own `tick`, `@Standalone`, `commands.activate` |
| 6 | [Provided values](milestone-6.md) | — | `@ValueAnnotation`, providers, value slots |
| 7 | [Change detection](milestone-7.md) | change detection | `@Changed`, `@Added`, stamps |
| 8 | [Observers](milestone-8.md) | lifecycle events and observers | `@OnAdd`, `@OnRemove`, `@OnCreate`, `@OnDestroy` |
| 9 | [Relationships](milestone-9.md) | entity relationships | `@Relation`, `@EntityRef`, `ChildOf`, `RelationStore<C>` |
| 10 | [Templates](milestone-10.md) | entity templates | `Template`, `derive`, spawning, per-spawn values |
| 11 | [Parallelism](milestone-11.md) | parallelism inside a system and between systems | worker threads from a `ThreadFactory`, conflict graph, `@Reads`/`@Writes`, `@Parallel` |
| 12 | [Serialization](milestone-12.md) | serialization | snapshots, codecs, catalogue, evolution |
| 13 | [Modularity and testing support](milestone-13.md) | modularity | separate-compilation checks, module path, `EngineConfig` filters, required non-empty groups, several engines, `ecs-testing` |

**Obligations for the revision of Milestones 4–13**, from the revision of Milestones 1–3: Milestone 7 stamps through
`$C$$TrackedView` (generated loops, writable stores chosen per table, observers), whose store and observer setters
raise the table's latest stamp on each change, and drops the `storeChanged` statics; Milestone 8 dispatches the events
of an immediate add at the next call on the world, its stores or queries, or the next tick, and passes views to
batches; Milestone 9 makes the target a getter-only `@EntityRef` property set by `RelationStore.add(commands,
source, target)`, rejects provisional handles in the `@EntityRef` setters of views on live rows, throws on target-less
adds, and drops `copyIn`/`storeBack`; Milestone 10 builds templates with `with(Class)` and `with(Class, Consumer)`
(a derived template's `with` starting from the base's values) and rejects relationship components; Milestone 11 lets
`@Parallel` systems record through `@Read` stores and gives each worker its own views; Milestone 12 serializes
properties, uses `@NotSerialized`, fills evolved columns from the defaults row (no `fillDefaults`), exposes
`serializedProperties()`, and rejects `null` in non-`@Nullable` properties on load; every milestone uses the accessor
baseline and `BenchmarkAllocationTest`.

Every milestone keeps steady-state zero allocation on the hot path, checked by exact per-thread counts, and states its
own throughput criteria against the accessor-structured baseline ([benchmark-gates](../decisions/benchmark-gates.md)),
under Milestone 1's harness rules (noise, non-regression and vectorizing-hardware reporting included). The Milestone 1
spike selected accessor interfaces over flyweights ([accessor-components](../decisions/accessor-components.md)):
Milestones 1–3 were revised at the spike's gate; Milestones 4–13 still show flyweight shapes in places and are revised
before their plans are written.

Milestone 1 is the largest: besides the path processor → generated system → `tick`, it carries every column kind,
index retirement, the spike on two machines and six library benchmarks. Each is a foundation that every later
milestone generates or measures against, and splitting them off would leave the first gate unable to judge the
generated loop's speed over real component shapes.

Example types keep one meaning across the documents: a component or host named in two milestones is the same
declaration, which a later milestone may show using its own features (a phase instead of `@Simulation`, more
parameters) but never gives another meaning; Milestone 12's evolved `Health` is that component as the game's code
changed after a save, as its text says.

Prerequisites from gaia and inject: one, per-injector condition properties in inject (Milestone 13, with its
workaround); gaia candidates that are not prerequisites are noted in Milestone 1 (a primitive `int` map).
