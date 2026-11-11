# Decisions

One line per design decision; each links to its record.

- [archetype-soa-storage](decisions/archetype-soa-storage.md) — Archetype tables with one primitive (or typed reference) array per component property.
- ~~[flyweight-components](decisions/flyweight-components.md) — Plain `@Component` classes, copied into reusable instances around each system call; the owner chose the more performant model, decided by benchmark at the start of Milestone 1.~~ Superseded by [accessor-components](decisions/accessor-components.md).
- [accessor-components](decisions/accessor-components.md) — Components are `@Component` interfaces of getter/setter properties, implemented by generated views over the columns; values are always set through views (spike result, adopted by the owner).
- [component-marker](decisions/component-marker.md) — Components carry `@Component` so their storage code is generated in their own module. — *Marked type is an interface since [accessor-components](decisions/accessor-components.md).*
- [group-annotations](decisions/group-annotations.md) — Groups are user annotations meta-annotated `@GroupingAnnotation`, marker and key at once. — *Retention rule superseded by [system-ordering](decisions/system-ordering.md).*
- ~~[parameter-resolution](decisions/parameter-resolution.md) — System parameters are resolved by type, `float` delta and `long` entity unannotated.~~ Superseded by [parameter-annotations](decisions/parameter-annotations.md).
- [parameter-annotations](decisions/parameter-annotations.md) — Parameters are resolved by type, except the delta (`@Delta float`) and the entity handle (`@EntityId long`), which are annotated.
- [system-kinds](decisions/system-kinds.md) — Kinds inferred from the signature; `@Interval` runs at most once per tick with a clamped accumulator; handles toggle systems. — *Handle lookup superseded by [unified-system-handles](decisions/unified-system-handles.md).*
- ~~[system-handles](decisions/system-handles.md) — `engine.system(host, method)` returns a system's activation handle directly from the engine.~~ Superseded by [typed-system-handles](decisions/typed-system-handles.md).
- ~~[typed-system-handles](decisions/typed-system-handles.md) — System method names are unique per class; `engine.system(host, method)` returns a sealed `SystemHandle<H>` (grouped or standalone) with `bean()`.~~ Superseded by [unified-system-handles](decisions/unified-system-handles.md).
- [unified-system-handles](decisions/unified-system-handles.md) — One `SystemHandle<H>` per system: `bean()`, `Optional<SystemGroup> group()`, its own `tick(delta)`; names unique per class.
- [standalone-systems](decisions/standalone-systems.md) — `@Standalone` defines a system outside any group, ticked on its own through its handle. — *Handle type superseded by [unified-system-handles](decisions/unified-system-handles.md).*
- [typed-stores](decisions/typed-stores.md) — Random access and command recording go through generated `Store<C>` subclasses, so call sites stay monomorphic. — *Operations superseded by [accessor-components](decisions/accessor-components.md): `get` and adds return views.*
- [entity-handles](decisions/entity-handles.md) — Entity handles are `long`s: 32-bit index, 31-bit generation; indices retire instead of wrapping.
- [inject-wiring](decisions/inject-wiring.md) — The engine is an inject singleton assembled from generated `@IntoSet` contributions.
- [engine-world-split](decisions/engine-world-split.md) — `World` holds the data, `Engine` runs the systems; hosts inject `World` directly and `Engine` through `Provider<Engine>` (confirmed by the owner).
- [deferred-commands](decisions/deferred-commands.md) — Structure is frozen while anything iterates; changes go to columnar buffers applied at tick end, `@Flush` or cursor close (accepted by the owner).
- [change-detection](decisions/change-detection.md) — Per-row added/changed stamps from a counter advanced at system starts, flushes and tick ends (of a group or of one system). — *Write-back stamping replaced by tracked views' setters ([accessor-components](decisions/accessor-components.md)).*
- [batched-observers](decisions/batched-observers.md) — Observers run per round in batches; removals capture values before rows move. — *Batches pass views ([accessor-components](decisions/accessor-components.md)).*
- [scheduling](decisions/scheduling.md) — Defined order, no numeric priorities (confirmed by the owner); every group is a graph of ordering and conflict edges (accepted); parallel execution once the user provides worker threads (decided by the owner). — *Ordering targets superseded by [system-ordering](decisions/system-ordering.md).*
- [system-ordering](decisions/system-ordering.md) — `@Before`/`@After` name a host or one precise system (`method` element, alone for the declaring class), within the same group.
- [group-phases](decisions/group-phases.md) — `@PhaseAnnotation` phases within a group; ecs ships `@Update` and `@Render` with pre and post phases.
- [provided-values](decisions/provided-values.md) — `@ValueAnnotation(T.class)` values returned by a provider system and taken by later systems, in unboxed slots.
- [aspect-annotation-name](decisions/aspect-annotation-name.md) — The aspect meta-annotation is `@AspectAnnotation`, leaving `Aspect` to the value type of `world.query`.
- [worker-threads](decisions/worker-threads.md) — A user-provided `ThreadFactory` switches parallelism on; groups are then parallel unless declared `parallel = false`.
- [relationships](decisions/relationships.md) — Relationships are `@Relation` components with one `@EntityRef` target and an intrusive reverse index. — *Target is a getter-only property, set by `RelationStore.add` ([accessor-components](decisions/accessor-components.md)).*
- [templates](decisions/templates.md) — Templates are private one-row tables of their target archetype; per-spawn values by overwriting adds. — *Values set through views ([accessor-components](decisions/accessor-components.md)).*
- [serialization](decisions/serialization.md) — Binary snapshots with a property catalogue and generated codecs; load fires observers as one round; `@NotSerialized` marks non-serialized properties.
- [module-structure](decisions/module-structure.md) — `ecs-processor`, `ecs`, `ecs-testing`, plus unpublished `ecs-tests` and `ecs-benchmarks`.
- [build-overrides](decisions/build-overrides.md) — `-Xlint:-processing` appended, `VisibilityModifier` for `GeneratedSystem`, and in benchmarks `VisibilityModifier` and `ParameterNumber` for the spike's flyweight code only (approved by the owner; narrowed once accessors won).
- ~~[benchmark-criteria](decisions/benchmark-criteria.md) — Throughput ratios against a flyweight-structured baseline (idiomatic baseline reported); allocation < 0.01 B/op plus an exact zero test; scaling benchmarks for parallelism.~~ Superseded by [benchmark-gates](decisions/benchmark-gates.md).
- [benchmark-gates](decisions/benchmark-gates.md) — Throughput ratios against an accessor-structured baseline (idiomatic reported); allocation gated by exact per-thread counts, JMH's `-prof gc` reported only (decided by the owner); scaling benchmarks for parallelism.
- [no-preview-features](decisions/no-preview-features.md) — No preview or incubator JDK features.
