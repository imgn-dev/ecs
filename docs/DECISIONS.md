# Decisions

One line per design decision; each links to its record.

- [archetype-soa-storage](decisions/archetype-soa-storage.md) — Archetype tables with one primitive (or typed reference) array per stored member (field or accessor pair); rows move by a typed copy per column.
- [flyweight-components](decisions/flyweight-components.md) — Plain `@Component` classes, copied into reusable instances around each system call; the owner chose the more performant model, decided by benchmark at the start of Milestone 1. — *Amended by [component-shapes](decisions/component-shapes.md).*
- [component-shapes](decisions/component-shapes.md) — Components are any non-final `@Component` class or interface: accessor pairs work on the columns directly, fields are copied as flyweights; one generated `$C$$Impl` per component.
- [component-marker](decisions/component-marker.md) — Components carry `@Component` so their storage code is generated in their own module.
- [group-annotations](decisions/group-annotations.md) — Groups are user annotations meta-annotated `@GroupingAnnotation`, marker and key at once. — *Retention rule superseded by [system-ordering](decisions/system-ordering.md).*
- ~~[parameter-resolution](decisions/parameter-resolution.md) — System parameters are resolved by type, `float` delta and `long` entity unannotated.~~ Superseded by [parameter-annotations](decisions/parameter-annotations.md).
- [parameter-annotations](decisions/parameter-annotations.md) — Parameters are resolved by type, except the delta (`@Delta float`) and the entity handle (`@EntityId long`), which are annotated.
- [system-kinds](decisions/system-kinds.md) — Kinds inferred from the signature; `@Interval` runs at most once per tick with a clamped accumulator; handles toggle systems. — *Handle lookup superseded by [unified-system-handles](decisions/unified-system-handles.md).*
- ~~[system-handles](decisions/system-handles.md) — `engine.system(host, method)` returns a system's activation handle directly from the engine.~~ Superseded by [typed-system-handles](decisions/typed-system-handles.md).
- ~~[typed-system-handles](decisions/typed-system-handles.md) — System method names are unique per class; `engine.system(host, method)` returns a sealed `SystemHandle<H>` (grouped or standalone) with `bean()`.~~ Superseded by [unified-system-handles](decisions/unified-system-handles.md).
- [unified-system-handles](decisions/unified-system-handles.md) — One `SystemHandle<H>` per system: `bean()`, `Optional<SystemGroup> group()`, its own `tick(delta)`; names unique per class.
- [standalone-systems](decisions/standalone-systems.md) — `@Standalone` defines a system outside any group, ticked on its own through its handle. — *Handle type superseded by [unified-system-handles](decisions/unified-system-handles.md).*
- [typed-stores](decisions/typed-stores.md) — Random access and command recording go through generated `Store<C>` subclasses over an abstract `StoreSupport` with one implementation, so call sites stay monomorphic.
- [entity-handles](decisions/entity-handles.md) — Entity handles are `long`s: 32-bit index, 31-bit generation; indices retire instead of wrapping.
- [inject-wiring](decisions/inject-wiring.md) — The engine is an inject singleton assembled from generated `@IntoSet` contributions.
- [engine-world-split](decisions/engine-world-split.md) — `World` holds the data, `Engine` runs the systems; hosts inject `World` directly and `Engine` through `Provider<Engine>` (confirmed by the owner).
- [deferred-commands](decisions/deferred-commands.md) — Structure is frozen while anything iterates; changes go to columnar buffers applied at tick end, `@Flush` or cursor close, each run of operations on one entity as one move (accepted by the owner).
- [change-detection](decisions/change-detection.md) — Per-row added/changed stamps from a counter advanced at system starts, flushes and tick ends (of a group or of one system).
- [batched-observers](decisions/batched-observers.md) — Observers run per round in batches; removals capture values before rows move.
- [scheduling](decisions/scheduling.md) — Defined order, no numeric priorities (confirmed by the owner); every group is a graph of ordering and conflict edges (accepted); parallel execution once the user provides worker threads (decided by the owner). — *Ordering targets superseded by [system-ordering](decisions/system-ordering.md).*
- [system-ordering](decisions/system-ordering.md) — `@Before`/`@After` name a host or one precise system (`method` element, alone for the declaring class), within the same group.
- [group-phases](decisions/group-phases.md) — `@PhaseAnnotation` phases within a group; ecs ships `@Update` and `@Render` with pre and post phases.
- [provided-values](decisions/provided-values.md) — `@ValueAnnotation(T.class)` values returned by a provider system and taken by later systems, in unboxed slots.
- [aspect-annotation-name](decisions/aspect-annotation-name.md) — The aspect meta-annotation is `@AspectAnnotation`, leaving `Aspect` to the value type of `world.query`.
- [aspect-matching](decisions/aspect-matching.md) — Aspects become bit masks tested once per table through the tables' listeners (the engine's and one per query); `SystemInfo.withAspect` carries a system's aspect; unresolved reusable aspects make their host wait, then fail.
- [query-cursors](decisions/query-cursors.md) — Cursor state lives in `Cursor`; pools reset with one store per call; store cursor reads go through a `$C$$Impl` view keyed by the table's `Columns` holder; `world.commands()` applies at the last return. The cursor loop's gap to a counted loop is accepted (2026-12-07).
- [worker-threads](decisions/worker-threads.md) — A user-provided `ThreadFactory` switches parallelism on; groups are then parallel unless declared `parallel = false`.
- [parallel-scheduler](decisions/parallel-scheduler.md) — One engine-wide scheduler runs a reduced graph that keeps keyless phase nodes; waking `k - 1`, workers leave before parking; per-participant state padded, `-Punpadded` measures the gain.
- [relationships](decisions/relationships.md) — Relationships are `@Relation` components with one `@EntityRef` target and an intrusive reverse index.
- [templates](decisions/templates.md) — Templates are private one-row tables of their target archetype; per-spawn values by overwriting adds.
- [serialization](decisions/serialization.md) — Binary snapshots with a member catalogue and generated codecs; load fires observers as one round.
- [module-structure](decisions/module-structure.md) — `ecs-processor`, `ecs`, `ecs-testing`, plus unpublished `ecs-tests` and `ecs-benchmarks`.
- [build-overrides](decisions/build-overrides.md) — `-Xlint:-processing` appended, a `VisibilityModifier` suppression for component classes with public fields in the processor-using modules, `VisibilityModifier` for `GeneratedSystem` and `ParameterNumber` for the spike in benchmarks (approved by the owner).
- [benchmark-criteria](decisions/benchmark-criteria.md) — Throughput ratios against a baseline of the same component shape (idiomatic baseline reported); allocation verified exactly per thread; scaling benchmarks for parallelism; `CommandsBenchmark` gated at ≥ 0.45 (1 %) and ≥ 0.35 (10 %) against a coalescing baseline that reuses the flush's lookups as the flush does (decided by the owner, 2026-12-04); Milestone 3's `QueryBenchmark` `SCAN` at ≥ 0.10 and `CursorScanBenchmark` at ≥ 0.20, set from the measurement after one perf pass (2026-12-06).
- [no-preview-features](decisions/no-preview-features.md) — No preview or incubator JDK features.
