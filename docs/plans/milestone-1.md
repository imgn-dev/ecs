# Milestone 1 implementation plan

Implements [Milestone 1](../milestones/milestone-1.md). Everything the milestone fixes (API sketch, checks, tests,
thresholds) applies as written; this plan adds the order of work, the classes, the mechanisms the milestone leaves to
the plan, and the points to verify first. Section numbers (§) refer to the [vision](../vision.md). Steps 1 and 2 are
done (facts in the [notes](milestone-1-notes.md)); the spike's outcome is
[component-shapes](../decisions/component-shapes.md), which steps 3–7 implement.

## Order of work

Each step ends with `./mvnw clean verify` green and a commit on `ecs-design`. Every compile dependency is added in
the step whose code first uses it, since the parent's `analyze-only` fails on unused declared ones; the lists below
are the end state.

1. **Build scaffolding** (all modules): dependencies, processor paths, Checkstyle suppressions, an empty
   `StepProcessor` in `ecs-processor`, a placeholder benchmark. Proves the two build risks below before any real code.
2. **Spike** (`ecs-benchmarks`): hand-written shapes, run on this machine, results recorded. Ends at the spike gate
   (see *Spike*): the work stops until the owner decides.
3. **Runtime** (`ecs`): API, SPI, storage, world, engine, groups, inject wiring; unit tests with hand-written
   descriptors and `$C$$Impl` classes in the generated shape, for both shapes.
4. **Processor** (`ecs-processor`): component and host models, checks, code generation; processor tests.
5. **End to end** (`ecs-tests`): fixtures of every shape through both processors, inject behaviours,
   `ZeroAllocationTest`.
6. **Library benchmarks and report** (`ecs-benchmarks`): per-shape baselines, allocation tests; results in
   `docs/benchmarks/milestone-1.md`.
7. **Records**: the results file, [build-overrides](../decisions/build-overrides.md) and
   [DECISIONS.md](../DECISIONS.md) for the narrowed `ParameterNumber` suppression, the notes and
   [PROGRESS.md](../PROGRESS.md). The spike's records (milestone functional criteria) are already in place:
   [milestone-1-spike](../benchmarks/milestone-1-spike.md), [component-shapes](../decisions/component-shapes.md),
   DECISIONS.md, vision §10.1, build-overrides.

## Step 1: build scaffolding

- **Versions.** JMH is not managed by the parent: add `jmh.version` to `ecs-parent` and manage `jmh-core` and
  `jmh-generator-annprocess`, after `./mvnw versions:display-dependency-updates` confirms the latest release (1.37 is
  the newest in the local repository metadata; the plugin decides). `exec-maven-plugin` is managed by the parent.
  JUnit, AssertJ, jspecify come from the parent.
- **`ecs-processor`**: `gaia-processing` (compile); `gaia-processing-testing`, `junit-jupiter`, `assertj-core` (test).
  `module-info`: `module be.imgn.ecs.processor { requires java.compiler; requires be.imgn.gaia.processing; provides
  javax.annotation.processing.Processor with be.imgn.ecs.processor.EcsProcessor; }`, plus the
  `META-INF/services` file for the class path. Step 1 ships an `EcsProcessor` whose only behaviour is a `NOTE` on
  `@Component` classes, used by the risk-1 check and replaced in step 4.
- **`ecs`**: `inject`, `gaia-core` (only if the code uses `Preconditions`; an unused one fails `analyze`), `jspecify`;
  test: `junit-jupiter`, `assertj-core`. `inject-processor` appended to `annotationProcessorPaths`
  (`combine.children="append"`), `-Xlint:-processing` appended to `compilerArgs` (approved override, §10.5). No
  `ecs-processor` on its path (Milestone 4).
- **`ecs-tests`**: `ecs` and `inject` (compile: generated descriptors, contributions and inject factories in its main
  sources use inject types directly, so `analyze` needs it declared); test: `ecs-processor` (for reactor order and
  `TestCompiler`), `inject-processor`, `gaia-processing-testing`, `junit-jupiter`, `assertj-core`. `ecs-processor` and
  `inject-processor` appended to `annotationProcessorPaths` for main and test compilation; `-Xlint:-processing`
  appended.
- **`ecs-benchmarks`**: `ecs`, `inject`, `jmh-core` (compile; `inject` for the same reason); test: `junit-jupiter`,
  `assertj-core`. Processor path: `ecs-processor`, `inject-processor`, `jmh-generator-annprocess`, appended;
  `-Xlint:-processing` appended. Two `exec-maven-plugin` executions, bound to no
  phase: `jmh` (`exec:exec@jmh`, `java -classpath %classpath org.openjdk.jmh.Main ${jmh.args}`) and `report`
  (`exec:exec@report`, the report tool of step 6). `exec:exec` and not `exec:java`: JMH forks inherit
  `java.class.path`, which `exec:java`'s class loader does not set.
- **Checkstyle**: one `checkstyle-suppressions.xml` per module needing it (`ecs`, `ecs-tests`, `ecs-benchmarks`),
  restating the parent's five entries verbatim and adding `VisibilityModifier` with the milestone's path patterns;
  `<suppressionsLocation>` points at it (the approved override; inject keeps its own suppressions file the same way).
  Added in step 1 for `ecs-benchmarks` (the spike needs public fields); for `ecs` and `ecs-tests` with their first
  component. They stay: under [component-shapes](../decisions/component-shapes.md), component classes with public
  fields test the field shape; `ecs` gets its file in step 3.
- **Risk 1, verified here: reactor `ecs-processor` on `annotationProcessorPaths`.** `ecs-tests` and
  `ecs-benchmarks` reference `ecs-processor` by coordinates on the processor path; Maven 3.10's reactor reader
  resolves it from the reactor when the build reaches `package`. Verified by `./mvnw clean verify` after deleting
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
  `StampingCursor` holding column arrays and `row`, a value-holder class implementing each interface. `@Setup` loads
  and instantiates all three (calling the unused ones through a separate, unmeasured call site), so class-hierarchy
  analysis sees several implementors, as in a real engine; the measured call sites receive only the receivers the
  workload really uses: the plain cursor in W1, W2 and W4, both cursors in W3.
- **Check**: a JUnit test (`SpikeEquivalenceTest`) runs each shape and `idiomatic` once on 1,000 entities and
  compares every column bit for bit, W3's stamp columns included.
- **Run**: through the report tool's runner (step 6 brings its library part forward: it runs JMH through
  `org.openjdk.jmh.runner.Runner`, reads `RunResult` scores and errors, and writes Markdown). Output:
  `docs/benchmarks/milestone-1-spike.md` with every cell, r with its interval, G with its interval, the W1-cells test of
  the decision rule, the ratios of both shapes to `idiomatic`, the fix-or-disqualify rule applied per shape and workload
  by `SpikeAllocationTest` (the benchmark thread's allocated bytes, exactly; JMH's `-prof gc` counts every thread, so
  its column is informative only), the statement that the x86-64 case is unmeasured, and the machine (JVM, CPU, cores,
  OS, virtualization: this is an OrbStack Linux VM on Apple silicon, 10 vCPUs, which the report states).
- **Spike gate.** No x86-64 machine with AVX2 is reachable from this environment, so by the decision rule the
  numbers go to the owner whatever the aarch64 result. The report gives the aarch64 verdict and asks the owner for
  either x86-64 numbers (the spike runs from the `ecs-benchmarks` jar with one command, given in the report) or a
  decision on the aarch64 result alone. Outcome: accessors won on aarch64 (G = 3.44), x86-64 is unmeasured, and the
  owner decided components of any shape ([component-shapes](../decisions/component-shapes.md)); the vision, the
  records, Milestones 1–3 and steps 3–7 below follow it.

## Step 3: runtime (`ecs`)

### Public API (`be.imgn.ecs`)

As sketched: `@Component`, `@GroupingAnnotation` (both `CLASS` retention), `@Read`, `@Delta`, `@EntityId`
(`CLASS` retention, `PARAMETER` target), `Engine`, `SystemGroup`, `World` (with `newValue(Class<C>)`), `EngineConfig`
(final, private constructor, `defaults()` returns one shared instance). Javadoc on every public type and member,
stating the exceptions of the sketch; `World`'s also states that structural calls from a running system are
unsupported until Milestone 2 (the milestone's non-goals), and that `add` copies the members (shallowly) and resolves
the value's class through a `ClassValue`. `@Component`'s Javadoc (today stale: fields only) states what a component is
(any non-final class or interface; accessor pairs, instance fields of any visibility, both), the constructor rule, and
the guidance with the spike's numbers (accessors avoid the per-call copy: 1.9 to 3.3 times faster on aarch64 in the
common case); `@Read`'s states that writing through a `@Read` parameter is unsupported (accessor writes reach storage,
fields are not written back).

### SPI (`be.imgn.ecs.spi`)

As sketched. Choices left open by the milestone:

- `ComponentDescriptor`: the constructor keeps `type` and a copy of `columns`; public final `type()`,
  `columnCount()` and `kind(int column)` serve the runtime (registry, table creation). Only the three abstract methods
  of the sketch are generated. Systems create `$C$$Impl` with `new` (a final field of the exact final class), so the
  descriptor has no other factory than `newValue()`.
- **Layout constant** (generated, not an SPI member: the runtime does not read it in Milestone 1):
  `public static final String LAYOUT` on `$C$$Component`. One line per column in layout order, lines joined by `\n`;
  a line is `<shape> <name> <kind> <type>`, separated by single spaces, the type last (it may contain spaces):
  `shape` is `F` (field) or `A` (accessor pair), `name` the field or accessor name, `kind` a `ColumnKind` name, `type`
  the resolved member type printed by the processor (canonical names, type arguments, wildcards, arrays, no
  annotations), e.g. `"A x FLOAT float\nF items REFERENCE java.util.List<com.example.Item>"`. Milestone 9 inserts the
  `@EntityRef` flag before the type. Why a `String` constant rather than an annotation on the descriptor: javac keeps
  it in the class file's `ConstantValue` attribute, so the processor reads it with `VariableElement.getConstantValue()`
  with no annotation type to declare in `ecs` and to match by name; it is one value to generate, compare and hash
  (Milestone 13); and the runtime could read it as a plain field later, without reflection. Its UTF-8 form is limited
  to 65,535 bytes (class-file constant); the processor reports a longer one as an error on the component.
- `Table`: `long[] entities`, `Object[] columns` (each a primitive or typed reference array), `int[] firstColumn`
  indexed by component id (`-1` when absent; length = component count), a `long[]` component mask, `int id`,
  `int size`, two `IntIntMap` transition caches (add, remove). `column(id)` is `firstColumn[id]`; the typed
  accessors are casts, `floats(c)` is `(float[]) columns[c]`, `references(c)` is `(Object[]) columns[c]` (the runtime
  type is the member's array type). `$attach` calls one accessor per column, once per table. Engine-only mutators
  (`append`, `swapRemove`, `moveRow`, `grow`) are public, documented as engine-only, as the milestone allows.
- **`$C$$Impl` contract** (generated public final class in the component's package; not an SPI type, called only by
  generated code): public no-argument constructor (own one-row columns, then the component's constructor);
  `public void $attach(Table table, int first)` (fetches its own columns from `first` on, in layout order);
  `public void $row(int row)`; `public void $load()` and `public void $store()` (the fields' copy; empty bodies for a
  component without fields); package-private `static void $copyIn(C value, Table table, int first, int row)` (the
  value copy, through the component's own members, for the descriptor). Per row a system calls `$row`, then `$load()`
  for a component with fields, the host method, then `$store()` for a component with fields that is not `@Read`
  (step 4, *Generation*).
- `GeneratedSystem`: `protected Table[] tables` (initial length 8, doubling in `addTable`), `protected int
  tableCount`, and the `SystemInfo`. System masks live in the engine, in an array parallel to its systems.
- `EngineContext.componentId(String)` returns `-1` for a component the `World` does not know; after `create`, the
  engine checks every `SystemInfo.components()` and fails engine build naming the component and the system
  (`Host#method`). The generated constructor only stores ids, so a `-1` never reaches a loop.
- `SystemInfo` copies its `components` varargs into an unmodifiable list.

### Internal (`be.imgn.ecs.internal`)

- `IntIntMap`: open addressing, linear probing, `int` keys and values, power-of-two capacity, load factor 0.5, the
  API proposed for gaia (`get`, `getOrDefault`, `put`, `size`); keys are component ids (≥ 0), so `-1` marks empty
  slots.
- `ComponentRegistry` (one per `World`): descriptors sorted by `type().getName()`, ids 0…n−1; a final holder
  `ComponentType` (`int id`, the descriptor, the default instance); binary-name lookup through a `HashMap<String,
  ComponentType>` built once (engine build only). Class lookup through a `ClassValue<ComponentType>`, so lookups neither
  box nor allocate after the first per class: `computeValue(c)` walks `c`, its superclass chain and every superinterface
  (each once) against a `HashMap<Class<?>, ComponentType>` of the registered types; none gives a shared
  `NOT_A_COMPONENT` sentinel, one gives its type, two or more give a new `ComponentType` marked ambiguous that names
  them (a component never extends another, so two hits are always two components). `add` accepts any of these classes;
  `has`, `remove` and `newValue` require the component type itself (`resolved.type() == c`), else IAE, so
  `newValue(Class<C>)` always returns a `C`.
- `EntityRecords`: `int[] generation`, `int[] table`, `int[] row`, an `int[]` free stack, grown by doubling.
  Handle = `(long) generation << 32 | index`, generation in 1…2^31−1 (starting at 1, so `0L` is never issued; bit 63
  never set). Destroying an entity frees its index (`table = -1`) and increments the generation; destroying an entity of
  generation 2^31−1 retires its index instead (`table = -2`, never pushed on the free stack). `isAlive`, `has` and
  `destroy` check both the generation and that the index is in use, so a forged handle carrying a freed index's
  next generation, or a retired index, is never alive.
  A package-private hook sets an index's generation for the retirement test.
- `Tables`: the table list (id = position), the empty-table root, a `HashMap<MaskKey, Table>` consulted only on a
  transition-cache miss (new combinations, setup only). A new table gets `firstColumn`, its columns (primitive arrays
  by `ColumnKind`, reference arrays through `newReferenceColumn`), initial capacity 16, and is offered to the
  table listener (the engine) once.
- Row moves: for each component of the source table present in the target, one `System.arraycopy` of one element per
  column; then `swapRemove` in the source, which moves the last row into the hole, nulls the vacated reference cells
  and returns the moved entity's handle (or `0L`), so `WorldImpl` updates that entity's record.
- `WorldImpl` (`@Singleton`, `@ExposeAs({World.class, WorldImpl.class})`, `@Inject (Set<ComponentDescriptor>,
  EngineConfig)`): the `World` contract of the sketch. Its constructor calls each descriptor's `newValue()` once and
  keeps the result in the `ComponentType` as the component's default instance (never handed out; Milestone 2's
  value-less adds copy from it). A `$C$$Impl` constructor that throws (a component constructor rejecting its zero-valued
  arguments) throws out of the `WorldImpl` constructor, so engine build fails with that exception for every component in
  the set, whether or not a system uses it. `add(entity, value)`: resolves `value.getClass()` (IAE for a non-component
  or an ambiguous class), checks the entity alive and the component absent (IAE; Milestone 2 makes it an overwrite),
  appends a row to the target table of the cached transition, runs `descriptor.copyIn(value, target,
  target.column(id), row)` on it, then moves the entity's other cells there; a throwing copy drops the appended row
  (`try`/`finally`, no catch), so the entity is left as it was.
  `newValue(type)`: `type.cast(descriptor.newValue())`.
- `EngineImpl` (`@Singleton`, `@ExposeAs(Engine.class)`, `@Inject (WorldImpl, Set<SystemContribution>,
  EngineConfig)`): calls each contribution's `create` with its `EngineContext`, checks component ids, sets masks,
  groups systems by `SystemInfo.group()` and sorts each group by host binary name, then declaration index (§7.9);
  registers itself as the world's table listener and matches every existing table, then each new one once (bit-set
  containment over the masks). `systems(G)` returns the cached `SystemGroupImpl` for `G.getName()`, or a new cached
  empty one for an unknown key. `EngineImpl` depends on `WorldImpl`, so a throwing component constructor fails the
  `World` before any system's `$C$$Impl` is created.
- `SystemGroupImpl.tick(delta)`: IAE unless `delta >= 0` and finite (one comparison pair, NaN fails it); ISE when
  the engine's `ticking` flag is set; sets it, runs each system's `run(delta)` in order, clears it in `finally`, so a
  throwing system stops the tick and the throwable propagates unchanged.
- `Wiring`: a class of `@Provides @Default` static methods for `EngineConfig` (`defaults()`), `Set<ComponentDescriptor>`
  and `Set<SystemContribution>` (empty).
- **Factories on the module path (risk 3).** `module-info` lists the factories inject-processor generates for
  `WorldImpl`, `EngineImpl` and `Wiring` in `provides be.imgn.inject.context.Factory with …`, by hand, from the
  processor's note. If javac rejects a `provides` naming a class generated in the same compilation, the
  `register-factories` goal of `inject-maven-plugin` (version `${inject.version}`) is used instead. inject's own
  `inject-examples-module` (v0.2.0) lists generated factories this way. `ecs` has a `module-info`, so its unit tests run
  on the module path, where `META-INF/services` entries are ignored: a unit test checks the module descriptor's
  `provides` instead, and the runtime tests construct `WorldImpl` and `EngineImpl` directly; injector-based behaviour is
  tested in `ecs-tests`, except the `@Default` empty sets: `WiringTest` builds an engine through an injector that
  finds only the runtime's own factories, since the tests contribute nothing.

### Unit tests

The milestone's runtime list. `ecs` has no `ecs-processor` on its path, so test components, their descriptors and
their `$C$$Impl` classes are hand-written in the generated shape, in `src/test/java/be/imgn/ecs/components` (patched
into the `be.imgn.ecs` module, so `privateLookupIn` stays within one module):

- `Position`, `Velocity`: accessor interfaces (`float x(); void x(float)`, …) with `PositionImpl`/`VelocityImpl`
  (one-row columns assigned before `super()`, `$attach`, `$row`, accessors on `c0[row]`, empty `$load`/`$store`,
  static `$copyIn` through the getters) and `PositionDescriptor`/`VelocityDescriptor`.
- `Health`: a field class (`public int points = 100`, `private int armor`, `private String title = ""`, a concrete
  method reading both private fields) with `HealthImpl` (`static final` `VarHandle`s from `privateLookupIn` for the
  private fields, `points` reached directly) and `HealthDescriptor`.
- `Inventory`: a field class with `private List<Item> items` and a concrete `items()` getter; `InventoryImpl` keeps the
  column in the wildcard form (`List<?>[]`) and copies through the `VarHandle` (step 4 explains why that needs no
  unchecked cast), so the `List<Item>` round-trip test (`world.add`, then a hand-written system calling `$load()` and
  asserting through `items()` that it sees the same instance) needs no suppression, and the column keeps the
  `List[]` runtime type after creation and growth.
- Test-local classes for the `World` cases: the user's own `Position` implementation, a subclass of `Health`, and a
  class implementing both `Position` and `Velocity` (rejected with IAE).

The hand-written classes keep the generated structure but not the `$` names Checkstyle rejects in sources
(`TypeName`, `MemberName`): `PositionImpl`, columns `c0`, `c1`, row `row`, handles `ARMOR`; the methods keep their
generated names (`MethodName` is suppressed in test sources by the parent). They write reference fields back without
the compare: Error Prone's `ReferenceEquality` (a warning, fatal under `-Werror`) rejects `!=` on `String` in
hand-written code, and the compare is the processor's, asserted on generated sources in step 4. Test systems are
hand-written `GeneratedSystem` subclasses. `ecs` sources thus carry no `@SuppressWarnings` (Milestone 2 adds the
approved one in `world.store`). `src/test` components with public fields are covered by the `VisibilityModifier`
suppression; `ecs` gets its `checkstyle-suppressions.xml` here (parent entries, that pattern,
`spi/GeneratedSystem.java`).

## Step 4: processor (`ecs-processor`)

- **`EcsProcessor`** (`StepProcessor`): `ComponentStep` (annotation `be.imgn.ecs.Component`) runs before `HostStep`
  (meta-annotation `be.imgn.ecs.GroupingAnnotation`, collecting annotated methods and grouping them by enclosing
  class). Annotations are matched by qualified name: `ecs-processor` does not depend on `ecs`. A third step,
  `LocalComponentStep` (`processesRootElements()`), finds `@Component` on local classes, which
  `RoundEnvironment` never returns: it scans each root type's tree with `com.sun.source.util.Trees` (a
  `TreePathScanner` over class declarations nested in method bodies, initializers and lambdas) and reports each one.
  `module-info` adds `requires jdk.compiler`. An anonymous class cannot carry `@Component` (`@Target(TYPE)`): javac
  reports it, and the test asserts javac's error.

### Component model

Built by `ComponentStep` for each component of this compilation and remembered across rounds (by binary name, failed
ones included, so a host never looks for a descriptor that is not written yet and never reports a second error).

- **Types in layout order.** The superclass chain from the topmost class below `Object` down to the component's direct
  superclass; then the interfaces: for each class of that chain, topmost first, then the component, its direct
  interfaces in `implements` order (for an interface component, its `extends` order), each visited depth-first with
  its superinterfaces before itself (the chain's topmost-first rule), each type once; the component last.
- **Members.** Per type, its instance fields (`transient` ones included, static ones skipped), then the accessor pairs
  whose getter it declares, each group by name. Fields come from `ElementFilter.fieldsIn(type.getEnclosedElements())`,
  never their order.
  Accessor candidates are `context.abstractMethods(component)` (abstract methods left to implementations, one per
  override-equivalent set; those implemented by a superclass or a public `Object` method excluded): a getter has no
  parameter and a non-`void` return, a setter one parameter and `void`, both non-generic; the pair matches by name
  with `types.isSameType` on the getter's return and the setter's parameter, resolved by
  `types.asMemberOf((DeclaredType) component.asType(), method)`. Any other abstract method is an error.
- **Member types.** Fields resolved with `context.asMemberOf(componentType, field)`, accessors as above, so a type
  variable of a generic supertype takes the component's type argument. A resolved type that still contains a type
  variable, or a member of a raw generic supertype (erased by `asMemberOf`), is the unresolved-type-variable error.
  `ColumnKind` from the primitive kind, `REFERENCE` otherwise; the column type is the resolved type's array; for a
  type that is not reifiable, the creation and wildcard form use the erasure's unbounded wildcard (`List<?>`).
- **Reach.** A field is reached directly when it is public or `MoreElements.isAccessible(field,
  packageOf(component))` holds (the two-argument form: `$copyIn` reads it through a `C`-typed value, so a `protected`
  field of another package does not count; a public field counts even in a package-private class of another package,
  since it is accessed as a member of `C`), and no other field of the layout types has its name (a `static` field
  below its class would hide it, an interface constant make it ambiguous); otherwise through a `VarHandle`, which
  finds it in its declaring class. Its declaring class must be accessible from the component's package (it is named as
  `D.class` and as the receiver cast), else an error. An accessor that is package-private in a supertype of another
  package cannot be overridden by `$C$$Impl`: an error. An accessor pair is called directly by the value copy when
  both methods are public or pass the same two-argument `isAccessible` test; otherwise (a `protected` pair of a
  supertype in another package, which `$C$$Impl` still overrides) through two `static final` `MethodHandle`s, its
  declaring type named as for fields.
- **Modules.** `context.elements().getModuleOf(declaring) != getModuleOf(component)` for any field's declaring class
  is the supertype-in-another-module error, whether or not the field would need a `VarHandle` (the milestone's rule,
  stated for every field); for an accessor pair, when it needs `MethodHandle`s (`privateLookupIn` needs the same
  module).
- **Constructor.** The no-argument non-private one, else the only non-private one; zero values per parameter:
  `0`, `0L`, `0f`, `0d`, `false`, `(byte) 0`, `(short) 0`, `(char) 0`, and `(T) null` with the parameter's type
  for references (exact for varargs and overloads; checked with javac 25 under `-Xlint:all`: no warning). A parameter
  type that has a type variable (a generic constructor) or a type the component's package cannot name is an error on
  the parameter, since `$C$$Impl` could not write that cast.
- **Earlier compilations.** A component that `context.isFromSource` says comes from a class file is read from its
  descriptor: `elements.getTypeElement` of `ClassName.of(component).generatedName("Component")`, its `LAYOUT` field and
  `getConstantValue()`; a missing descriptor or constant is the milestone's error on the system parameter. Milestone 1
  needs one fact from it: whether any line is a field (`F`), which decides the `$load`/`$store` calls. A component of
  this compilation not modelled yet (held back by gaia for an unresolved type) makes `HostStep` return the host, so it
  is processed in a later round.

### Checks

Every check of the milestone's processor test list, each reported with `Diagnostics` on the offending element (the
component, the member, the constructor, the parameter or the method):

- Component type: final (records and enums included), annotation type, generic, inner, local (`LocalComponentStep`),
  sealed, `private` (effective visibility); a supertype, transitively, annotated `@Component`.
- Members: an abstract method that is not an accessor pair; a getter without its setter, a setter without its getter;
  a `final` instance field; a field or method declared or inherited (`Object`'s excepted) whose name starts with `$`;
  two stored members with the same name; a field of a supertype in another module, or a `protected` accessor pair of
  one; an unresolved type variable; a
  member type not accessible from the component's package (each declared type in it: arguments, bounds, array
  components); no stored member (until tags).
- Constructors: several non-private ones without a no-argument one, only private ones, the chosen one declaring checked
  exceptions.
- Added by this plan (otherwise javac would fail on generated code): a `VarHandle` field or a `MethodHandle`
  accessor whose declaring class the component's package cannot name (this narrows the vision: see *Decisions taken
  by this plan*); an accessor `$C$$Impl` cannot override; a layout constant over 65,535 UTF-8 bytes; a constructor
  parameter type with a type variable or that the component's package cannot name; `@Delta` and `@EntityId` on one
  parameter (otherwise one of them would be ignored).
- Systems and hosts: as the milestone lists. The interception check matches what inject 0.2.0 intercepts: an
  annotation present on the method or its class whose type is directly annotated
  `be.imgn.inject.InterceptingAnnotation`; `@Nullable` is matched as the type-use annotation
  `org.jspecify.annotations.Nullable` on the parameter type.

### Generation

With gaia's `JavaFile` and `GeneratedSources` (which adds `@Generated`), names from `ClassName.generatedName`
(`ClassName.of(component).generatedName("Impl")`, `"Component"`; `ClassName.generatedName(method, "System")`;
`ClassName.of(host).generatedName("Systems")`); methods through `Method.newConstructorBuilder()` and
`Method.overriding(method, componentType, types)`. Generated names: columns `$c<i>`, row `$row`, handles `$h<i>`
(`VarHandle`) and `$get<i>`/`$set<i>` (`MethodHandle`), typed views `$view<i>` (`i` = layout index). `$C$$Impl`, for a
mixed abstract class `Mob extends Body` (`Body` declares `private int armor` in this package; `Mob` declares `public
String name` and the pair `float x()`/`x(float)`):

```java
public final class $Mob$$Impl extends Mob {
    private static final VarHandle $h0;
    static {
        try {
            $h0 = MethodHandles.privateLookupIn(Body.class, MethodHandles.lookup())
                    .findVarHandle(Body.class, "armor", int.class);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }
    private int[] $c0;      // armor (Body)
    private String[] $c1;   // name (Mob, field)
    private float[] $c2;    // x (Mob, accessor pair)
    private int $row;

    public $Mob$$Impl() {
        $c0 = new int[1];   // JEP 513: own fields assigned before super(...), no initializers
        $c1 = new String[1];
        $c2 = new float[1];
        super();            // or super(0, (String) null, ...) with zero values
    }
    public void $attach(Table table, int first) {
        $c0 = table.ints(first);
        $c1 = (String[]) table.references(first + 1);
        $c2 = table.floats(first + 2);
    }
    public void $row(int row) { $row = row; }
    @Override public float x() { return $c2[$row]; }
    @Override public void x(float x) { $c2[$row] = x; }
    public void $load() {
        $h0.set((Body) this, $c0[$row]);
        name = $c1[$row];
    }
    public void $store() {
        $c0[$row] = (int) $h0.get((Body) this);
        String $v1 = name;   // generated locals start with $ too: never shadow a field
        if ($c1[$row] != $v1) { $c1[$row] = $v1; }
    }
    static void $copyIn(Mob value, Table table, int first, int row) {
        table.ints(first)[row] = (int) $h0.get((Body) value);
        table.references(first + 1)[row] = value.name;
        table.floats(first + 2)[row] = value.x();
    }
}
```

- `VarHandle` calls are exact: the receiver cast to the declaring class (`(Box<?>) this` when it is generic), the value
  cast to the erasure of the field's declared type (`(Object) $c3[$row]` for a field typed `T`), the result cast to it
  (`(int)`, `(List<?>)`); javac reports no redundant cast on signature-polymorphic calls (checked with javac 25).
- **Accessors through `MethodHandle`s** (a `protected` pair `float x()`/`x(float)` declared in `a.Base`, a supertype
  in another package of the same module): `$C$$Impl` overrides the pair on its column as usual; only the value copy
  goes through the handles, `private static final MethodHandle $get<i>, $set<i>`, assigned in the static initializer
  beside the `VarHandle`s:

  ```java
  var $lookup = MethodHandles.privateLookupIn(Base.class, MethodHandles.lookup());
  $get2 = $lookup.findVirtual(Base.class, "x", MethodType.methodType(float.class));
  $set2 = $lookup.findVirtual(Base.class, "x", MethodType.methodType(void.class, float.class));
  // in $copyIn: table.floats(first + 2)[row] = (float) $get2.invokeExact((Base) value);
  // in Milestone 2's $copyOut: $set2.invokeExact((Base) into, table.floats(first + 2)[row]);
  ```

  `invokeExact` with exact types: the receiver cast to the declaring class, the result cast to the erasure of the
  member type (`(float)`, `(List<?>)`), the argument of that erased static type without a cast (javac reports a cast
  to the argument's own type as redundant). `invokeExact` declares `Throwable`, so a copy method using handles wraps
  its body in one `try` whose `catch (RuntimeException | Error e)` rethrows and whose `catch (Throwable e)` throws an
  `UndeclaredThrowableException`. Checked with javac 25 under `-Xlint:all -Werror` (a direct `value.x()` on the
  `C`-typed value is rejected, the handle form compiles and runs).
- **Non-reifiable member types.** Accessor pairs and directly reached fields need the typed column: field
  `List<Item>[] $c<i>`, filled with `$view<i>(new List<?>[1])` in the constructor and
  `$view<i>(table.references(…))` in `$attach`, through the one helper the milestone allows,
  `@SuppressWarnings("unchecked") private static List<Item>[] $view<i>(Object[] column)`. A field reached through a
  `VarHandle` needs none: its column field is declared in the wildcard form (`List<?>[] $c<i>`, filled with a checked
  `(List<?>[])` cast), and the handle takes and returns the erasure, so `$load`/`$store`/`$copyIn` compile without an
  unchecked cast (checked with javac 25 under `-Xlint:all`; `(List<Item>) h.get(self)` would warn). `$copyIn` writes
  every reference through `table.references(…)[row]` (`Object[]`), so it needs no view. The only
  `@SuppressWarnings` in generated code is thus the view helper, one per such column, in `$C$$Impl` only. Raw member
  types use the wildcard form and need no helper.
- `$store()` compares a reference field before writing it (`!=`), writes primitives unconditionally; accessor setters
  store without comparing. A component without fields has empty `$load`/`$store` (kept for a uniform contract).
- `$C$$Component`: `@IntoSet(ComponentDescriptor.class)`, `@Inject` public constructor
  `super(C.class, ColumnKind…)`; `LAYOUT`; `newValue()` returns `new $C$$Impl()`; `copyIn` delegates to
  `$C$$Impl.$copyIn((C) value, table, column, row)` (a checked cast; `add` resolved the class first);
  `newReferenceColumn` switches on the layout index (`new String[capacity]`, `new List<?>[capacity]`,
  `new List<?>[capacity][]`), IAE for a primitive column.
- `$Host$$method$$System` (final, in the host's package): fields `host`, the component ids, a `World` when a parameter
  takes it (`context.world()`), and one `private final $C$$Impl` per component parameter initialized with `new`; the
  constructor takes the `SystemInfo`, the host, the `World` if any and one `int` id per component, and calls
  `super(info)`. `run(delta)`: per table, `n = table.size()`, skip when 0, `impl.$attach(table, table.column(id))` per
  component, `table.entities()` into a local only with `@EntityId`; per row `impl.$row(row)` per component,
  `$load()` per component with fields, the host call with the arguments in declared order, `$store()` per component
  with fields that is not `@Read`.
- `$Host$$Systems`: `@IntoSet(SystemContribution.class)`, `@Inject` constructor taking `Provider<Host>`; `create`
  calls `get()` once, resolves the ids with `context.componentId(binaryName)`, and builds one `SystemInfo` and one
  system per method in declaration order.

### Tests

gaia-processing-testing, the milestone's list, every compiling case with
`withOptions("-Xlint:all,-processing", "-Werror")` and `hadNoWarnings()`:

- `ComponentGenerationTest`: generated sources per column kind as field and as accessor pair; accessor interface,
  field class, mixed abstract class, non-component superclass with fields; private field and package-private field of
  a supertype in another package (a `static final` `VarHandle` from `privateLookupIn`, no other reflection); a
  `protected` accessor pair of a supertype in another package (`$get<i>`/`$set<i>` `MethodHandle`s from
  `privateLookupIn`, `invokeExact` with exact types in `$copyIn`, the pair still overridden on its column);
  `transient` (a column) and static (none) fields; type-variable field; constructor with zero values; raw and wildcard
  member types; parameterized, bounded-wildcard and generic-array types (one view helper per such column, counted, and
  no other `@SuppressWarnings` in any generated source); `LAYOUT` in layout order (chain from the topmost,
  interfaces depth-first, component last; fields before pairs; by name), an accessor inherited along two paths as one
  line; `$store()`'s reference compare and the setter's plain store, asserted on the source.
- `ComponentErrorsTest`: one case per component check, asserting `hadErrorContaining(message).onLine(line)`.
- `SystemGenerationTest` and `SystemErrorsTest`: `@Read`, `@Delta`, `@EntityId`, `World` parameters, a static nested
  host, `$load`/`$store` calls per shape; one case per system and host check.
- `SeparateCompilationTest`: a first compilation's class output (`Compilation.generatedFiles()`) written to a JUnit
  `@TempDir` and prepended to `-classpath` (with `java.class.path`) in a second one, for: the layout read from
  `LAYOUT` (a host over a field component and over an accessor component, asserting the `$load`/`$store` calls), and
  the missing-descriptor error (the component compiled without `EcsProcessor`). The supertype in another module (a
  field, and a `protected` accessor pair): a first compilation of a named module with the supertype, then the
  component's module compiled with `--module-path` on that output.
- `LocalComponentTest`: the local class error; the anonymous case asserts javac's own error.

The fixtures need `be.imgn.ecs` annotations and the SPI types the generated code references; they are stubs with the
real signatures (`Table` with its typed accessors included) in `ecs-processor`'s test resources,
`src/test/resources/stubs`, compiled with each fixture (the milestone says test sources; see *Decisions taken by this
plan*), together with `inject` as a test dependency of
`ecs-processor` for `@Inject`, `@IntoSet`, `Provider` and `InterceptingAnnotation` (non-compile scopes are ignored by
`analyze`). Fixture components whose constructor calls a setter declare it package-private: javac's `this-escape`
lint (part of `-Xlint:all`) warns on a public or protected constructor of a public class calling an overridable
method, and not on a package-private one (checked with javac 25). Drift between stubs and `ecs` is caught by
`ecs-tests`, which compiles the same shapes against the real `ecs` under `-Werror`.

## Step 5: end to end (`ecs-tests`)

- `src/main/java/be/imgn/ecs/tests/components`: `Position`, `Velocity` (accessor interfaces), `Sprite` (fields, with
  `Layer`), `Target` (`public long entity`), `Stamina` (a field class with a private field and defaults set by its
  package-private constructor; not `Health`, the name Milestones 2 and 3 use for a class with a public no-argument
  constructor), `Shield` (an abstract class inheriting a `protected` accessor pair from `ShieldBase` in
  `be.imgn.ecs.tests.components.base`, reached by the value copy through `MethodHandle`s), `Mob` (a mixed abstract
  class: extends the non-component `Body` with a field, declares fields and accessor pairs, a concrete method using
  both, a package-private constructor setting a default through a setter), `Inventory` (accessor pair of `List<Item>`,
  so the suppressed view helper compiles under the module's `-Werror`), and the `@Simulation` group annotation. The
  existing step 1 `Position` class becomes the interface. `src/test/java`: hosts and tests.
- Components stay in `src/main`, so their generated classes land in `target/generated-sources`, which the parent
  excludes from Error Prone. Hosts in `src/test` get their systems and contributions in `generated-test-sources`, which
  it does not exclude: `@Generated` turns Error Prone's warnings off there, its errors (NullAway included) still apply,
  and generated systems pass them (every field assigned in the constructor, no `null` argument).
- Tests of the milestone's end-to-end list: `move` and `forget` over several tables; systems over `Stamina` (fields
  reached directly and through `VarHandle`s) and `Mob` (the mix); `Shield` round-tripping through `newValue`,
  `world.add` and a system; `@Read` fields not written back; `newValue` of each
  shape holding the defaults (constructor values, setter-set defaults, zeros for an interface) and `world.add` copying
  them; `@EntityId`; ordering across hosts. inject behaviours: the generated factories exist; `TargetCleanup` (no
  `@Inject` constructor, reached only through `Provider<TargetCleanup>`) gets inject's default factory (**risk 4**:
  inject-processor 0.2.0's `GatherStage` seeds default factories from `Provider<T>` targets and `PlanStage` creates
  them, so this is expected to hold; if it does not, the work stops and the owner is asked, since `Provider<Host>` is
  the owner's decision); `@Default` empty sets beside contributions; a `@Singleton` host shared with application code;
  `World` injected into a host; `Provider<Engine>` in a host; an `Injector.builder()` override seen by the system.
- **Isolated fixtures.** A component whose constructor throws on its zero-valued arguments cannot sit in the module's
  sources: every injector of `ecs-tests` would fail. `IsolatedFixture` (test helper) compiles it with `TestCompiler` and
  both processors, in two fixtures (with a host whose system uses it, and alone, used by no system), writes the class
  output (classes and service files) to a `@TempDir`, and creates the injector with a `URLClassLoader` over it (parent:
  the test class loader) as context class loader, which inject's `ServiceLoader.load(Factory.class)` uses. In both, the
  test expects the constructor's exception from `getInstance(Engine.class)`, thrown while the `World` creates its
  default instances. The interception compile error uses `TestCompiler` with both processors, as before.
- `ZeroAllocationTest` exactly as the milestone states (`move` over accessors, `forget` over fields; churn adds a
  `world.newValue` value kept across iterations), plus the handle paths: the `@Recharge` systems over `Stamina` (a
  private field through a `VarHandle`) and `Shield`, and churn re-adding both, so `$copyIn` runs through a `VarHandle`
  and `MethodHandle`s.
- Engine build and injector creation time: a single-shot JMH benchmark (`EngineBuildBenchmark`,
  `Mode.SingleShotTime`) in `ecs-benchmarks` over the same fixture shape, reported with the step 6 results (no gate).

## Step 6: library benchmarks and report

- **Layout.** One package per benchmark under `be.imgn.ecs.benchmarks` (`iteration`, `fragmentation`, `fieldkinds`,
  `entityid`, `groupoverhead`, `churn`, `build`), each holding the benchmark class, its hosts, its group annotations
  (one per shape: `@IterationAccessor`, `@IterationField`, …) and its baselines; components in
  `be.imgn.ecs.benchmarks.components`: accessor interfaces `Position`, `Velocity`, `Target`, `Mixed`, `Wide`, `One`,
  field classes `PositionFields`, `VelocityFields`, `TargetFields`, `MixedFields`, `WideFields`, `OneFields`, and
  marker components. The single injector of a benchmark builds every host of the module but ticks only its own groups;
  `@Setup` builds the entities of both shapes (the same counts, separate tables).
- **Methods** per the milestone: `accessor` and `field` tick the shape's group (`SystemGroup.tick(DELTA)`);
  `accessorBaseline`, `fieldBaseline` and `idiomaticBaseline` call a baseline's `run(DELTA)`; `GroupOverheadBenchmark`
  has `accessor`, `accessorBaseline`, `idiomaticBaseline`; `WorldChurnBenchmark` only `generic` (destroy one,
  create one, `world.add` of a `Position` and a `Velocity` from `world.newValue` values made in setup).
- **Baselines over the same arrays.** Each baseline is a hand-written `GeneratedSystem` subclass, created by a
  hand-written `SystemContribution` of its package (`@IntoSet(SystemContribution.class)`, `@Inject` constructor taking
  the package's `@Singleton` `Baselines` holder, to which `create` hands the systems; `SystemInfo` group: a name no
  `tick` uses). The engine matches tables to them as to generated systems, so they walk the very tables and arrays of
  the library method (the entities column and the `World` instance included, for `EntityIdBenchmark`); the benchmark
  gets them from `injector.getInstance(Baselines.class)` after `Engine`. Shape baselines reproduce §4.3 for their
  shape: per table `attach(table, table.column(id))`, per row `row(row)`, for fields `load()` and `store()`, a
  monomorphic call to the same host method as the library system. Their implementation classes
  (`PositionBaseline implements Position`, `PositionFieldsBaseline extends PositionFields`, …) are the spike's cursor
  shapes (`PositionCursor`) with `$C$$Impl`'s structure: columns fetched from the table in `attach`, `row`, `load`,
  `store`; Checkstyle-valid names, as in step 3. The `String` member of `MixedFields` is written back only when
  `!Objects.equals(column[row], value)` (`!=` on `String` fails Error Prone's `ReferenceEquality` in hand-written code;
  with references unchanged, as the workload has them, both stop at the identity test); the enum member keeps `!=`.
  `idiomaticBaseline` indexes the arrays directly, as the spike's `Idiomatic*System`, over the accessor shape's
  tables. No baseline takes more than seven parameters, so the `baseline` alternative of the `ParameterNumber`
  suppression is removed (`spike` stays).
- `IterationBenchmark`, `FragmentationBenchmark` (six one-`byte` marker components, 64 tables per shape),
  `FieldKindsBenchmark` (`MIXED`, `WIDE`), `EntityIdBenchmark` (a quarter of the targets dead), `GroupOverheadBenchmark`
  (accessor shape only: 8 hosts × 8 methods; four marker components, whose 15 non-empty subsets give the 15 empty
  matching tables, created and emptied in setup; the baseline calls 64 hand-written loop classes through
  `GeneratedSystem.run`, each walking the same 16 tables), `WorldChurnBenchmark`, each with the milestone's workloads,
  thresholds and `@Param` sizes.
- **Allocation tests** (`src/test`, one per benchmark package, e.g. `IterationAllocationTest`): for every workload and
  library method (`accessor`, `field`, `generic`), with 1,000 entities (the workload's own count when smaller: 100 in
  `GroupOverheadBenchmark`; the spike's test uses 1,000 too), the benchmark state is set up through a package-private
  `setUp(workload, entities)` that the JMH `@Setup` delegates to, then the benchmark method runs 20,000 times, and the
  benchmark thread's allocated bytes over 2,000 more are exactly 0. The support checks and the
  measurement (`isThreadAllocatedMemorySupported()`, `isThreadAllocatedMemoryEnabled()`, two consecutive readings
  equal) live in one test helper, `AllocationProbe`, as `SpikeAllocationTest` does them.
- **Report tool** (`be.imgn.ecs.benchmarks.report.BenchmarkReport`, main class run by `exec:exec@report`): a
  `milestone-1` report beside `spike`, running the selected benchmarks through JMH's `Runner` without `-prof gc` (not a
  criterion), computing each ratio, its relative error and the rerun rule, and writing Markdown to a file named on the
  command line (no `System.out`, so Error Prone's `SystemOut` stays an error without a suppression).
- Results in `docs/benchmarks/milestone-1.md`: every cell's `accessor` / `accessorBaseline` and `field` /
  `fieldBaseline` ratio against its threshold, the ratios to `idiomaticBaseline` and `accessor` / `field`,
  `WorldChurnBenchmark`'s throughput, `EngineBuildBenchmark`'s times, the allocation tests' outcome, machine (and the
  x86-64 case as unmeasured unless such a machine runs it).
- `JmhSmokeTest`: every benchmark through `Runner` with 0 forks, one 100 ms iteration, the smallest size.

## Step 7: records

- `docs/benchmarks/milestone-1.md` (step 6).
- [build-overrides](../decisions/build-overrides.md): the `ParameterNumber` suppression narrowed to `spike` packages;
  its *Consequences* unchanged (the view helper stays the only suppression in generated code). The matching line of
  [DECISIONS.md](../DECISIONS.md).
- [milestone-1-notes](milestone-1-notes.md): facts established in steps 3–6; [PROGRESS.md](../PROGRESS.md).

## Decisions taken by this plan

- A component constructor that throws on zero-valued arguments fails engine build with an `IllegalStateException`
  naming the component, with the exception as its cause, and asking for a non-private no-argument constructor; the
  generated descriptor's `newValue()` builds it (Checkstyle's `IllegalCatch` forbids that catch in the runtime).
- An accessor pair declared with a raw type is a compile error (`ComponentErrorsTest.rawAccessorType`): its
  override in `$C$$Impl` would repeat the raw type and fail user builds under `-Werror`. An accessor declaring checked
  exceptions is a compile error too, since the value copy calls it directly.
- `componentId` returns `-1` for an unknown component, so engine build can name the system.
- The report tool runs JMH through its API rather than parsing JSON (no JSON dependency), without `-prof gc` for the
  library benchmarks.
- The layout constant is `public static final String LAYOUT` on the descriptor, in the line format above, read with
  `getConstantValue()`; Milestone 1 uses it to know whether an earlier compilation's component has fields.
- `$C$$Impl` carries the value copy (`$copyIn`, package-private static) so its `VarHandle`s and `MethodHandle`s stay
  private; the
  descriptor delegates. Systems create `$C$$Impl` with `new`; the descriptor's only factory is `newValue()`.
- Generated member names `$c<i>`, `$row`, `$h<i>`, `$get<i>`, `$set<i>`, `$view<i>`, `$attach`, `$load`, `$store`,
  `$copyIn`.
- Accessors the value copy cannot call directly (a `protected` pair of a supertype in another package) go through
  `static final` `MethodHandle`s from `privateLookupIn` in `$C$$Impl`'s static initializer, called with `invokeExact`
  with exact types inside one `try` per copy method (`RuntimeException` and `Error` rethrown, any other `Throwable`
  wrapped in `UndeclaredThrowableException`); such a pair in a supertype of another module is a compile error.
- The `World` creates one default instance per descriptor at construction (`newValue()`), kept in `ComponentType`;
  a throwing component constructor therefore fails the `World`, hence engine build, for every component in the set.
- `ComponentDescriptor` has public final `type()`, `columnCount()` and `kind(int)` beyond the milestone's SPI sketch,
  for the runtime's registry and table creation.
- `ecs-processor` takes `inject` as a test dependency (the milestone lists gaia-processing-testing, JUnit and AssertJ)
  and keeps its fixture stubs in `src/test/resources/stubs` rather than test sources.
- The engine-build and injector-creation times the milestone reports for the `ecs-tests` fixture are measured by
  `EngineBuildBenchmark` (`Mode.SingleShotTime`) in `ecs-benchmarks`, over a fixture of the same shape.
- Benchmark allocation tests run at 1,000 entities (100 for `GroupOverheadBenchmark`), which is not a workload size.
- The check on a `VarHandle` field (or `MethodHandle` accessor) whose declaring class the component's package cannot
  name narrows the vision, which accepts every non-component supertype: a component with a private field in a
  package-private superclass of another package is rejected, since `D.class` cannot be named in generated code (its
  public fields and accessor pairs are reached directly, as members of `C`).
- A field reached through a `VarHandle` keeps its column in the wildcard form and calls the handle with erased types,
  so no unchecked cast is needed for it; `VarHandle` calls cast the receiver to the declaring class.
- `$load`/`$store` exist on every `$C$$Impl`; systems call them only for components with fields.
- `World.add` resolves subclasses and implementations; `has`, `remove` and `newValue` take the component type itself.
- Interfaces in layout order: depth-first with superinterfaces first, per class of the chain topmost first.
- Five checks beyond the milestone's list, which would otherwise surface as javac errors in generated code or ignore an
  annotation (above).
- A field whose name another field of the layout types declares (a hiding `static` field, an interface constant) is
  reached through a `VarHandle`, never rejected: static fields are never stored and never an error.
- `World.add` copies the value into a row appended to the target table before the entity's row moves, and drops
  that row if the copy throws, so a failed add leaves the entity as it was.
- Local components are found with the `Trees` API (`requires jdk.compiler`).
- Hand-written classes in `ecs` tests and benchmark baselines use Checkstyle-valid names; `ecs` tests write references
  back without comparing; the `MixedFields` baseline compares its `String` with `Objects.equals`.
- Benchmark baselines are hand-written `GeneratedSystem`s fed by the engine's matching; one package per benchmark; the
  `baseline` alternative of the `ParameterNumber` suppression goes.
- Test components whose constructor calls a setter use a package-private constructor (`this-escape` lint).
- Isolated fixtures (throwing constructor) run in their own class loader.

Where these differ from the milestone's wording (stubs, test dependency, the build benchmark's fixture), no behaviour
or criterion changes; the declaring-class check narrows the vision (above). The narrowed suppression is recorded in
step 7, the rest in the code-gate summary.

## Exit

All tests and `./mvnw clean verify` green from an empty `be/imgn/ecs` local repository; every library benchmark meets
its threshold (rerun rule included) and every allocation test reads exactly 0 bytes; the records updated (step 7). Then
the implementation review (separate agent) and the code gate.
