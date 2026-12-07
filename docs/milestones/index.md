# Milestones

Work packages in order; each document holds scope, non-goals, modules, API sketch, usage examples, dependencies,
prerequisites from gaia/inject, test requirements and acceptance criteria. The design they implement is the approved
[vision](../vision.md).

| # | Milestone | Required features delivered (brief's list) | Also delivers |
|---|---|---|---|
| 1 | [Thin end-to-end slice](milestone-1.md) | cache-friendly storage; dependency injection; low allocation (harness and exact zero-allocation test) | component-model spike (§10.1), JMH harness and baselines, `@Component` descriptors, `World`/`Engine` beans, per-entity systems, groups, `tick` |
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
| 14 | [The guide](milestone-14.md) | — | `ecs-docs`: the user guide at imgn.dev/ecs, compiled examples, system declaration stated at every entry point |

Every milestone keeps steady-state zero allocation on the hot path and states its own throughput criteria against
the flyweight-structured baseline ([benchmark-criteria](../decisions/benchmark-criteria.md)), under Milestone 1's
harness rules (noise, non-regression and vectorizing-hardware reporting included). If the Milestone 1 spike selects
accessor interfaces over flyweights, Milestones 1–3 are revised at the spike's gate and Milestones 4–13 before their
plans are written.

Milestone 1 is the largest: besides the path processor → generated system → `tick`, it carries every column kind,
index retirement, the spike on two machines and six library benchmarks. Each is a foundation that every later
milestone generates or measures against, and splitting them off would leave the first gate unable to judge the
generated loop's speed over real component shapes.

Example types keep one meaning across the documents: a component or host named in two milestones is the same
declaration, which a later milestone may show using its own features (a phase instead of `@Simulation`, more
parameters) but never gives another meaning; Milestone 12's evolved `Health` is that component as the game's code
changed after a save, as its text says.

Prerequisites from gaia and inject: per-injector condition properties in inject (Milestone 13), now in inject's
0.2.1-SNAPSHOT; gaia candidates that are not prerequisites are noted in Milestone 1 (a primitive `int` map).
