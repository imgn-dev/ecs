# Milestone 1 implementation notes

Facts established while implementing the [plan](milestone-1.md), kept for the code-gate summary.

## Step 1: build scaffolding

- JMH 1.37 is the latest release (`versions:display-dependency-updates`).
- **Risk 1 resolved:** `./mvnw clean verify` after deleting `~/.m2/repository/be/imgn/ecs` passes; the reactor
  `ecs-processor` on `annotationProcessorPaths` of `ecs-tests` emits its NOTE on a `@Component` of its main sources.
- **Risk 2 resolved:** JMH's generated sources (`@State`, `@Param`, `@Setup`, `Blackhole`) compile under
  `-Xlint:all -Werror` with no exclusion; `@Param` fields may be private, so benchmark classes need no
  `VisibilityModifier` suppression.
- Two parent checks conflicted with the approved design; the owner approved targeted suppressions
  ([build-overrides](../decisions/build-overrides.md)): `VisibilityModifier` for `GeneratedSystem.java` in `ecs`,
  `ParameterNumber` for `spike` and `baseline` packages in `ecs-benchmarks`.

## Step 2: spike

- Shapes in `be.imgn.ecs.benchmarks.spike`; `SpikeEquivalenceTest` checks both shapes against the idiomatic loop bit
  for bit (columns, W3's stamp column and latest stamp) after three ticks of every workload.
- The idiomatic W4 loop calls a never-inlined per-row method indexing the arrays, so the three shapes of W4 all pay a
  per-row call; W4's idiomatic ratio is therefore not comparable with W1's.
- **`-prof gc` cannot apply the allocation rule.** JMH 1.37's `GCProfiler` reads
  `ThreadMXBean.getTotalThreadAllocatedBytes()`: every thread, JMH's own included (about 7 KB/s here). At 53 ticks/s
  (W2, 1M entities) that is 130 B/op for the flyweight shape, and the idiomatic loop, which allocates nothing, shows
  over 1 B/op in its slow cells. The rule is therefore applied exactly by `SpikeAllocationTest` (benchmark thread
  alone, 2,000 ticks after 20,000 of warm-up, as `ZeroAllocationTest` will): 0 bytes for every shape and workload.
  The same limit applied to the library benchmarks' `gc.alloc.rate.norm` < 0.01 B/op criterion; at the spike gate the
  owner replaced it with the exact per-thread count for every benchmark workload
  ([component-shapes](../decisions/component-shapes.md)).
- The spike runs on another machine with `./mvnw clean verify` then
  `java -jar ecs-benchmarks/target/ecs-benchmarks-0.1.0-SNAPSHOT.jar spike <report.md>` (dependencies in
  `target/lib`, on the manifest class path).

## Steps 3–6: runtime, processor, end to end, benchmarks

- **Risk 3 resolved:** javac accepts `provides be.imgn.inject.context.Factory with …` naming the factories
  inject-processor generates in the same compilation; `ecs`'s `module-info` lists the five (`WorldImpl`, `EngineImpl`,
  the three `Wiring` methods), so `register-factories` is not needed. `ModuleDescriptorTest` checks them.
- **Risk 4 resolved:** inject-processor gives `TargetCleanup`, which has no `@Inject` constructor and is reached only
  through the generated contribution's `Provider<TargetCleanup>`, a default factory
  (`InjectTest.factoriesExistForTheHosts`).
- **inject 0.2.1-SNAPSHOT.** inject-processor 0.2.0 generated raw-typed factories for `@Provides` methods returning a
  parameterized type, so `Wiring`'s `@Default` empty sets failed `-Xlint:all -Werror`. Fixed in inject; ecs depends on
  0.2.1-SNAPSHOT until inject 0.2.1 is released, then pins it (the owner's workflow, ruling of 2026-12-03 in the
  [implementation review](../reviews/milestone-1-implementation-review.md)).
- **`@Default` sets.** `Wiring` provides `EngineConfig.defaults()` and empty `Set<ComponentDescriptor>` and
  `Set<SystemContribution>` as `@Default` bindings: contributions replace them (`InjectTest`), and with nothing
  contributed an injector builds an empty engine (`WiringTest`, in `ecs`, on the module path).

## Implementation review

The minor findings of the [implementation review](../reviews/milestone-1-implementation-review.md) are fixed, each
with a test; the decisions are in the plan:

- A field whose name another field of the layout types declares (a hiding `static` field, an interface constant) is
  reached through a `VarHandle` rather than rejected, so static fields stay never stored and never an error.
- Public fields and accessor pairs of a package-private superclass of another package are reached directly, as
  members of the component; only the private fields of such a class stay rejected.
- `World.add` copies the value before the entity's row moves, so a throwing copy leaves the entity as it was.
- A constructor parameter type with a type variable, or one the component's package cannot name, and `@Delta` with
  `@EntityId` on one parameter, are compile errors.
