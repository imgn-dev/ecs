# Milestone 1 implementation plan

Implements [Milestone 1](../milestones/milestone-1.md). Everything the milestone fixes (API sketch, checks, tests,
thresholds) applies as written; this plan adds the order of work, the classes, the mechanisms the milestone leaves to
the plan, and the points to verify first. Section numbers (§) refer to the [vision](../vision.md).

## Order of work

Each step ends with `./mvnw verify` green and a commit on `ecs-design`.

1. **Build scaffolding** (all modules): dependencies, processor paths, Checkstyle suppressions, an empty
   `StepProcessor` in `ecs-processor`, a placeholder benchmark. Proves the two build risks below before any real code.
2. **Spike** (`ecs-benchmarks`): hand-written shapes, run on this machine, results recorded. Ends at the spike gate
   (see *Spike*): the work stops until the owner decides.
3. **Runtime** (`ecs`): API, SPI, storage, world, engine, groups, inject wiring; unit tests with hand-written
   descriptors in the generated shape.
4. **Processor** (`ecs-processor`): models, checks, code generation; processor tests.
5. **End to end** (`ecs-tests`): fixtures through both processors, inject behaviours, `ZeroAllocationTest`.
6. **Library benchmarks and report** (`ecs-benchmarks`); results in `docs/benchmarks/milestone-1.md`.
7. **Records**: [flyweight-components](../decisions/flyweight-components.md), [DECISIONS.md](../DECISIONS.md), vision
   §10.1, [build-overrides](../decisions/build-overrides.md) (suppression active or not), as the milestone's
   functional criteria require.

## Step 1: build scaffolding

- **Versions.** JMH is not managed by the parent: add `jmh.version` to `ecs-parent` and manage `jmh-core` and
  `jmh-generator-annprocess`, after `./mvnw versions:display-dependency-updates` confirms the latest release (1.37 is
  the newest in the local repository metadata; the plugin decides). `exec-maven-plugin` is managed by the parent.
  JUnit, AssertJ, jspecify come from the parent.
- **`ecs-processor`**: `gaia-processing` (compile); `gaia-processing-testing`, `junit-jupiter`, `assertj-core` (test).
  `module-info`: `module be.imgn.ecs.processor { requires java.compiler; requires be.imgn.gaia.processing; provides
  javax.annotation.processing.Processor with be.imgn.ecs.processor.EcsProcessor; }`, plus the
  `META-INF/services` file for the class path. Step 1 ships `EcsProcessor` with no step doing anything.
- **`ecs`**: `inject`, `gaia-core` (only if the code uses `Preconditions`; an unused one fails `analyze`), `jspecify`;
  test: `junit-jupiter`, `assertj-core`. `inject-processor` appended to `annotationProcessorPaths`
  (`combine.children="append"`), `-Xlint:-processing` appended to `compilerArgs` (approved override, §10.5). No
  `ecs-processor` on its path (Milestone 4).
- **`ecs-tests`**: `ecs` (compile); test: `ecs-processor` (for reactor order and `TestCompiler`), `inject-processor`,
  `gaia-processing-testing`, `junit-jupiter`, `assertj-core`. `ecs-processor` and `inject-processor` appended to
  `annotationProcessorPaths` for main and test compilation; `-Xlint:-processing` appended.
- **`ecs-benchmarks`**: `ecs`, `jmh-core` (compile); test: `junit-jupiter`, `assertj-core`. Processor path:
  `ecs-processor`, `inject-processor`, `jmh-generator-annprocess`. Two `exec-maven-plugin` executions, bound to no
  phase: `jmh` (`exec:exec@jmh`, `java -classpath %classpath org.openjdk.jmh.Main ${jmh.args}`) and `report`
  (`exec:exec@report`, the report tool of step 6). `exec:exec` and not `exec:java`: JMH forks inherit
  `java.class.path`, which `exec:java`'s class loader does not set.
- **Checkstyle**: one `checkstyle-suppressions.xml` per module needing it (`ecs`, `ecs-tests`, `ecs-benchmarks`),
  restating the parent's five entries verbatim and adding `VisibilityModifier` with the milestone's path patterns;
  `<suppressionsLocation>` points at it (the approved override; inject keeps its own suppressions file the same way).
  Added in step 1 for `ecs-benchmarks` (the spike needs public fields); for `ecs` and `ecs-tests` with their first
  component. If the spike selects accessors, the files go (see *Spike*).
- **Risk 1, verified here: reactor `ecs-processor` on `annotationProcessorPaths`.** `ecs-tests` and
  `ecs-benchmarks` reference `ecs-processor` by coordinates on the processor path; Maven 3.10's reactor reader
  resolves it from the reactor when the build reaches `package`. Verified by `./mvnw verify` after deleting
  `~/.m2/repository/be/imgn/ecs` (the milestone's criterion), with a processor that emits a `NOTE` in a test
  fixture. `ecs-tests` also declares `ecs-processor` as a test dependency, so the reactor builds it first;
  `ecs-benchmarks` declares it the same way (test scope; `analyze` ignores non-compile scopes). If resolution
  fails: structural blocker, raised at once.
- **Risk 2, verified here: JMH's generated sources under `-Xlint:all -Werror`.** Error Prone already skips
  `target/generated-sources`; javac's lint does not. A placeholder benchmark with `@State`, `@Param`, `@Setup` and a
  `Blackhole` compiles in step 1. If javac warns on JMH's code, the warning and the narrowest exclusion are submitted
  to the owner before use (milestone, *Modules*).

## Step 2: spike

Package `be.imgn.ecs.benchmarks.spike`, class `ComponentModelSpike` with methods `flyweight`, `accessor`,
`idiomatic`, `@Param` `workload` (`W1`…`W4`) and `entities` (10k, 100k, 1M; JMH forks each combination separately, so
profiles do not leak between workloads), harness rules of the milestone (`@Fork(3)`, heap flags, 5 × 1 s).

- **Data**: per table, `float[]` columns and a `long[]` entities column, sized exactly; W3 two equal tables, the
  tracked one with `int[] changed` and the current counter.
- **Flyweight shape**: plain classes in `spike.components` (`Position`, `Velocity`, `Wide` with 16 floats, `One`),
  static `load`/`store` helpers in the exact generated shape (§4.3), a final system class per workload whose `run`
  walks its tables and calls a final host's method; W3 runs the stamping variant on the tracked table (bit compare
  with `Float.floatToRawIntBits`, stamp and per-table flag) and the plain one on the other; W4 marks the host method
  `@CompilerControl(DONT_INLINE)`.
- **Accessor shape**: interfaces `PositionView` (`x()`, `x(float)`, …), final cursor classes `PlainCursor` and
  `StampingCursor` holding column arrays and `row`, a value-holder class implementing each interface; `@Setup` calls
  all three through the measured call sites before the first iteration, so the profile and class hierarchy match a
  real engine.
- **Check**: a JUnit test (`SpikeEquivalenceTest`) runs each shape and `idiomatic` once on 1,000 entities and
  compares every column bit for bit, W3's stamp columns included.
- **Run**: through the report tool's runner (step 6 brings its library part forward: it runs JMH through
  `org.openjdk.jmh.runner.Runner`, reads `RunResult` scores and errors, and writes Markdown), with `-prof gc`.
  Output: `docs/benchmarks/milestone-1-spike.md` with every cell, r with its interval, G with its interval,
  `gc.alloc.rate.norm`, and the machine (JVM, CPU, cores, OS, virtualization: this is an OrbStack Linux VM on
  Apple silicon, 10 vCPUs, which the report states).
- **Spike gate.** No x86-64 machine with AVX2 is reachable from this environment, so by the decision rule the
  numbers go to the owner whatever the aarch64 result. The report gives the aarch64 verdict and asks the owner for
  either x86-64 numbers (the spike runs from the `ecs-benchmarks` jar with one command, given in the report) or a
  decision on the aarch64 result alone. If accessors are chosen, the work stops for the revisions the milestone
  names; steps 3 onward assume flyweights.

## Step 3: runtime (`ecs`)

### Public API (`be.imgn.ecs`)

As sketched: `@Component`, `@GroupingAnnotation` (both `CLASS` retention), `@Read`, `@Delta`, `@EntityId`
(`CLASS` retention, `PARAMETER` target), `Engine`, `SystemGroup`, `World`, `EngineConfig` (final, private constructor,
`defaults()` returns one shared instance). Javadoc on every public type and member, stating the exceptions of the
sketch.

### SPI (`be.imgn.ecs.spi`)

As sketched. Choices left open by the milestone:

- `Table`: `long[] entities`, `Object[] columns` (each a primitive or typed reference array), `int[] firstColumn`
  indexed by component id (`-1` when absent; length = component count), a `long[]` component mask, `int id`,
  `int size`, two `IntIntMap` transition caches (add, remove). `floats(int column)` is `(float[]) columns[column]`;
  generated code calls these once per table per run. Engine-only mutators (`append`, `swapRemove`, `moveRow`,
  `grow`) are public, documented as engine-only, as the milestone allows.
- `GeneratedSystem`: `protected Table[] tables` (initial length 8, doubling in `addTable`), `protected int
  tableCount`, the `SystemInfo`, and a package-private `long[] mask` the engine sets from `info.components()`.
- `EngineContext.componentId(String)` returns `-1` for a component the `World` does not know; after `create`, the
  engine checks every `SystemInfo.components()` and fails engine build naming the component and the system
  (`Host#method`). The generated constructor only stores ids, so a `-1` never reaches a loop.
- `SystemInfo` copies its `components` varargs into an unmodifiable list.

### Internal (`be.imgn.ecs.internal`)

- `IntIntMap`: open addressing, linear probing, `int` keys and values, power-of-two capacity, load factor 0.5, the
  API proposed for gaia (`get`, `getOrDefault`, `put`, `size`); keys are component ids (≥ 0), so `-1` marks empty
  slots.
- `ComponentRegistry`: descriptors sorted by `type().getName()`, ids 0…n−1; a `ClassValue<ComponentType>` (a final
  holder of `int id` and the descriptor, or a shared `NOT_A_COMPONENT` sentinel), so lookups neither box nor allocate
  after the first; binary-name lookup through a `HashMap<String, ComponentType>` built once (engine build only).
- `EntityRecords`: `int[] generation`, `int[] table`, `int[] row`, an `int[]` free stack, grown by doubling.
  Handle = `(long) generation << 32 | index`, generation in 1…2^31−1 (starting at 1, so `0L` is never issued; bit 63
  never set). Destroy increments the generation; at 2^31−1 the index is retired (not pushed on the free stack).
  A package-private hook sets an index's generation for the retirement test.
- `Tables`: the table list (id = position), the empty-table root, a `HashMap<MaskKey, Table>` consulted only on a
  transition-cache miss (new combinations, setup only). A new table gets `firstColumn`, its columns (primitive arrays
  by `ColumnKind`, reference arrays through `newReferenceColumn`), initial capacity 16, and is offered to the
  table listener (the engine) once.
- Row moves: for each component of the source table present in the target, one `System.arraycopy` of one element per
  column; then `swapRemove` in the source, which moves the last row into the hole, updates the moved entity's record
  and nulls the vacated reference cells.
- `WorldImpl` (`@Singleton`, `@ExposeAs({World.class, WorldImpl.class})`, `@Inject (Set<ComponentDescriptor>,
  EngineConfig)`): the `World` contract of the sketch; `add` throws IAE when the component is present (Milestone 2
  makes it an overwrite); `add` with a non-component class throws IAE through the sentinel.
- `EngineImpl` (`@Singleton`, `@ExposeAs(Engine.class)`, `@Inject (WorldImpl, Set<SystemContribution>,
  EngineConfig)`): calls each contribution's `create` with its `EngineContext`, checks component ids, sets masks,
  groups systems by `SystemInfo.group()` and sorts each group by host binary name, then declaration index (§7.9);
  registers itself as the world's table listener and matches every existing table, then each new one once (bit-set
  containment over the masks). `systems(G)` returns the cached `SystemGroupImpl` for `G.getName()`, or a new cached
  empty one for an unknown key.
- `SystemGroupImpl.tick(delta)`: IAE unless `delta >= 0` and finite (one comparison pair, NaN fails it); ISE when
  the engine's `ticking` flag is set; sets it, runs each system's `run(delta)` in order, clears it in `finally`, so a
  throwing system stops the tick and the throwable propagates unchanged.
- `Wiring`: a class of `@Provides @Default` static methods for `EngineConfig` (`defaults()`), `Set<ComponentDescriptor>`
  and `Set<SystemContribution>` (empty).
- **Factories on the module path (risk 3).** `module-info` lists the factories inject-processor generates for
  `WorldImpl`, `EngineImpl` and `Wiring` in `provides be.imgn.inject.context.Factory with …`, by hand, from the
  processor's note. If javac rejects a `provides` naming a class generated in the same compilation, the
  `register-factories` goal of `inject-maven-plugin` (version `${inject.version}`) is used instead. Exercised on the
  module path only in Milestone 13; here the class path, plus a unit test that the service file lists them.

### Unit tests

The milestone's runtime list, with test components and their descriptors hand-written in the generated shape
(`src/test/java/.../components`, covered by the `ecs` Checkstyle suppression); `newInstance()` defaults. Here the
`List<Item>` round-trip reads its column through a `List<?>[]` view, so `ecs` sources carry no `@SuppressWarnings`
other than the approved one in `world.store` (Milestone 2); the typed view through the generated helper is tested
in `ecs-tests`.

## Step 4: processor (`ecs-processor`)

- **`EcsProcessor`** (`StepProcessor`): `ComponentStep` (annotation `be.imgn.ecs.Component`) runs before `HostStep`
  (meta-annotation `be.imgn.ecs.GroupingAnnotation`, collecting annotated methods and grouping them by enclosing
  class). Annotations are matched by qualified name: `ecs-processor` does not depend on `ecs`.
- **Component layout.** For a component of this compilation, from its fields in declaration order. For one from an
  earlier compilation, from its descriptor's `load` signature (parameter types in order, generic signatures kept in
  class files), because the order of `getEnclosedElements` for class-file symbols is not specified; a missing
  descriptor is the milestone's compile error. Components seen by `ComponentStep` in any round are remembered, so a
  host compiled in the same round as its components never looks for a descriptor that is not written yet.
- **Checks**: every check of the milestone's processor test list, each reported with `Diagnostics` on the offending
  element. The interception check looks for any annotation on the method or its class (and their meta-annotations)
  that is itself annotated `be.imgn.inject.InterceptingAnnotation`; `@Nullable` is matched as the type-use annotation
  `org.jspecify.annotations.Nullable` on the parameter type.
- **Correction to the milestone**: the slot limit counts `load(C, columns..., row)`: one slot for `C`, one per column
  (an array is one slot whatever its element type) and one for `row`, so 253 fields compile and 254 do not for every
  field type. The milestone's "126 and 127 `long` fields" would hold only for `long` values, not `long[]` columns;
  the test uses 253/254 `long` fields instead. Recorded as a deviation at the code gate.
- **Generation** with gaia's `JavaFile` and `GeneratedSources`, names from `ClassName.generatedName`:
  - `$C$$Component`: as the milestone states; `copyIn` casts `value` once to `C`; `newReferenceColumn` switches on the
    column index (`new String[capacity]`, `new List<?>[capacity]`); for every reference column `store` compares
    before writing.
  - `$Host$$method$$System`: the §4.3 loop; per table: `table.column(id)` once per component, column arrays into
    locals (`(String[]) table.references(c)`; a parameterized field type through the private static
    `@SuppressWarnings("unchecked")` helper, one per such column and class), `table.entities()` only with
    `@EntityId`; `@Read` components are loaded and never stored; `World` is a final field from `context.world()`.
  - `$Host$$Systems`: `@IntoSet(SystemContribution.class)`, `@Inject` constructor taking `Provider<Host>`; `create`
    calls `get()` once and builds one `SystemInfo` and one system per method in declaration order.
- **Tests**: gaia-processing-testing, the milestone's list. The fixtures need `be.imgn.ecs` annotations and the SPI
  types the generated code references; as the milestone states, they are declared in `ecs-processor`'s test sources
  (stubs with the real signatures, in `src/test/resources/stubs`, compiled with each fixture). Drift between stubs
  and `ecs` is caught by `ecs-tests`, which compiles the same shapes against the real `ecs` under `-Werror`.

## Step 5: end to end (`ecs-tests`)

- `src/main/java/.../components`: the milestone's components (`Position`, `Velocity`, `Sprite` with `Layer`,
  `Target`, a `List<Item>` component) and the `@Simulation` group annotation; `src/test/java`: hosts and tests.
- Tests of the milestone's end-to-end list. inject behaviours: the generated factories exist; `TargetCleanup` (no
  `@Inject` constructor, reached only through `Provider<TargetCleanup>`) gets inject's default factory (**risk 4**:
  if inject-processor 0.1.1 does not create a default factory for a type reached only through `Provider<T>`, the
  generated contribution falls back to depending on `Host` itself and the owner is told, since decision 5 of the
  milestones gate then needs inject support).
- The interception compile error: `TestCompiler` with both processors and a fixture intercepting annotation.
- `ZeroAllocationTest` exactly as the milestone states.
- Engine build and injector creation time for this fixture, measured in a test and written to the report (no gate).

## Step 6: library benchmarks and report

- One group annotation per benchmark class (`@IterationGroup`, …), so the single injector of a benchmark builds every
  host of the module but ticks only its own systems. Components in `benchmarks.components`.
- `IterationBenchmark`, `FragmentationBenchmark`, `FieldKindsBenchmark`, `EntityIdBenchmark`,
  `GroupOverheadBenchmark` (8 hosts × 8 methods, the 15 empty tables made by adding and removing a marker), and
  `WorldChurnBenchmark` (`generic` only), each with the milestone's workloads, methods and `@Param` sizes.
- **Report tool** (`be.imgn.ecs.benchmarks.report.BenchmarkReport`, main class run by `exec:exec@report`): runs the
  selected benchmarks through JMH's `Runner` with `-prof gc`, computes each ratio, its relative error and the rerun
  rule, and writes Markdown to a file named on the command line (no `System.out`, so Error Prone's `SystemOut` stays
  an error without a suppression). The spike uses its weighted geometric mean.
- Results in `docs/benchmarks/milestone-1.md`: every cell against its threshold, `gc.alloc.rate.norm`, machine.
- `JmhSmokeTest`: every benchmark through `Runner` with 0 forks, one 100 ms iteration, the smallest size.

## Decisions taken by this plan

- `componentId` returns `-1` for an unknown component, so engine build can name the system (above).
- The report tool runs JMH through its API rather than parsing JSON (no JSON dependency).
- Column order of another compilation's component comes from its descriptor's `load` signature.

None changes the vision or a record; they are listed in the code-gate summary.

## Exit

All tests and `./mvnw verify` green from an empty `be/imgn/ecs` local repository; every library benchmark meets its
threshold (rerun rule included) with `gc.alloc.rate.norm` < 0.01 B/op; the records updated (step 7). Then the
implementation review (separate agent) and the code gate.
