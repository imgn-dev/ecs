# Plan: Milestone 6

Implements [Milestone 6](../milestones/milestone-6.md) (provided values) on the Milestone 5 code. The milestone
document is the specification; this plan settles how, and the details the milestone leaves open. It was written
while Milestone 4 was being implemented, against [Milestone 4's plan](milestone-4.md) and [Milestone 5's
plan](milestone-5.md); where their code ends up different (`Schedule`'s inputs and cycle messages, the processor's
`processingOver` graph, the standalone metadata), the owning step adapts this plan to it and records the difference.

## Order of work

Milestone 6's branches start once Milestone 5 is complete on `ecs-design`, its review fixes included. Four branches
off `ecs-design`, each a worktree under `.claude/worktrees/`, squashed and merged back:

1. `m6-runtime` (step 1) and `m6-processor` (step 2), in parallel, merged in either order. Each passes
   `./mvnw clean verify` alone: the runtime's additions are new types and a `values()` method with a default, so the
   code the current processor generates still compiles and runs; the processor names runtime types by name only, its
   tests declare them in stubs, and no source of `ecs-tests` or `ecs-benchmarks` uses a value annotation until step 3
   (`be.imgn.ecs.ValueAnnotation` absent, its steps find nothing).
2. `m6-e2e` (step 3), after both: end-to-end tests, separately compiled cases and `ZeroAllocationTest`.
3. `m6-bench` (step 4), after both, in parallel with step 3: the benchmarks and their allocation tests.
4. Step 5 (records) on `ecs-design`.

`./mvnw clean verify` passes on each branch before it merges, and on `ecs-design` after each merge.

### Plan check amendments

The [plan check](../reviews/milestone-6-plan-check.md) found no blocker; these points override the steps below:

- `HostStep` checks that a value annotation read from a class file has its `$V$$Value` beside it, as Milestone 4
  does for phases, reported on the parameter or method, with a compile-error test on a separately compiled annotation.
- Two providers of one value in the same host are a compile error whatever the host's conditions.
- `ValueStep` rejects any `T` whose erasure differs from the type itself, enclosing types included
  (`Outer<T>.Inner`).
- A processor test asserts `values()` of a host with several providers and consumers, one method both providing and
  consuming.
- The end-to-end test of an engine with no value annotation builds it and ticks it.
- `OrderBenchmark`'s `providerEdges` variant times `Values`' edge derivation (uses mapped to systems) with the order.
- `Values` sorts uses by (host, method) before checking, so every message names its systems in a stable order.
- Array type names use the plan's form (binary component name plus `[]`); step 5 amends the milestone sketch.

## Contract between generated code and the runtime

Steps 1 and 2 run in parallel, so they share these signatures exactly. Everything else is the owning step's choice.

```java
// be.imgn.ecs
@Retention(CLASS) @Target(ANNOTATION_TYPE) public @interface ValueAnnotation { Class<?> value(); }

// be.imgn.ecs.spi
public final class FloatValue {                       // public no-argument constructor; holds 0f until set
    public float get();
    public void set(float value);
}
// BooleanValue, ByteValue, ShortValue, CharValue, IntValue, LongValue, DoubleValue: the same, with their type
public final class ObjectValue<T> {                   // public no-argument constructor; holds null until set
    public @Nullable T get();
    public void set(@Nullable T value);
}

public abstract class ValueDescriptor {
    // NPE on null; value: the annotation's binary name; type: a binary name, a primitive's name ("float"), or an
    // array's component name followed by "[]" per dimension ("int[]", "com.example.Camera[]")
    protected ValueDescriptor(String value, ColumnKind kind, String type);
    public final String value(); public final ColumnKind kind(); public final String type();
}

public record ValueUse(String host, String method, String value, ColumnKind kind, String type, boolean provides,
        boolean nullable) {}                          // NPE on null; nullable: the provider's return or the parameter

public abstract class SystemContribution {
    public List<ValueUse> values() { return List.of(); }   // new; constants, called before create
}

public interface EngineContext {
    ValueDescriptor value(String binaryName);   // new; ISE once the engine is built; IAE if no descriptor (never
                                                // reached: engine build checked every use before any factory)
}
```

`kind` is `ColumnKind.REFERENCE` for every reference and array type. The kind and type names are the same strings on
both sides, so the engine compares them with `equals`.

Generated value descriptor, for every annotation type marked `@ValueAnnotation`, in the annotation's package:

```java
@Singleton
@IntoSet(ValueDescriptor.class)
public final class $ActiveCamera$$Value extends ValueDescriptor {
    private final ObjectValue<Camera> slot = new ObjectValue<>();

    @Inject
    public $ActiveCamera$$Value() {
        super("com.example.ActiveCamera", ColumnKind.REFERENCE, "com.example.Camera");
    }

    public ObjectValue<Camera> slot() {
        return slot;
    }
}
```

A primitive value's descriptor holds the matching final slot (`FloatValue` for `float.class`); an array value's
holds `ObjectValue<int[]>`.

The contribution overrides `values()` when any of its systems provides or consumes a value, one `ValueUse` per
provision and per consumed parameter, in declaration order, and obtains each slot in `create` with a checked cast,
once per value per contribution, before the systems:

```java
@Override
public List<ValueUse> values() {
    return List.of(
            new ValueUse("game.Interpolation", "renderAlpha", "game.RenderAlpha", ColumnKind.FLOAT, "float", true,
                    false));
}

// in create(EngineContext context):
var value0 = (($RenderAlpha$$Value) context.value("game.RenderAlpha")).slot();
```

Generated systems take each slot as a constructor argument after the query arguments, in parameter order (a provider
takes its own slot last). A provider stores the returned value after the interval prelude, if any:

```java
@Override
public void run(float delta) {
    slot.set(host.renderAlpha());
}
```

A consumer reads every slot once, after the interval prelude and before `Queries.begin` or the loop, into a local
named after the parameter's position (`value0`, ...), and passes the local to every call; a non-`@Nullable` reference
consumer checks it once:

```java
var value0 = activeCamera.get();
if (value0 == null) {
    throw new IllegalStateException("Value com.example.ActiveCamera has not been provided, or its provider returned "
            + "null: annotate the parameter @Nullable, or tick the provider first");
}
```

The engine maps each `ValueUse` to its system by `host` and `method` (unique per class since Milestone 4).

## Step 1: runtime (`ecs`)

### Public API (`be.imgn.ecs`)

- **`ValueAnnotation`**, documented with the vision's `RenderAlpha` and `ActiveCamera` examples: what `T` may be, the
  provider and consumer rules, the order, the initial value and the nullness rule, and that values are transient.

### SPI (`be.imgn.ecs.spi`)

- The nine slot classes, `ValueDescriptor`, `ValueUse`, `SystemContribution.values()` and `EngineContext.value`, as in
  the contract. Slots are final classes with a private field and final accessors (Checkstyle rejects public mutable
  fields).

### Internal (`be.imgn.ecs.internal`)

- **`Wiring`**: `@Provides @Default static Set<ValueDescriptor> valueDescriptors()`, returning `Set.of()`; its
  generated factory joins `module-info.java`'s `provides` list.
- **`EngineImpl`** takes `Set<ValueDescriptor>`. Before it calls any `create`, a new internal `Values` class checks,
  in this order, each failure an ISE:
  1. Descriptor merge by `value()`: two descriptors for one value fail, naming it.
  2. Every `ValueUse` of every contribution: a value with no descriptor fails, naming the value and the system ("its
     annotation's module is absent, or was compiled without ecs-processor"); a kind or type mismatch fails, naming the
     value, the system and both types ("recompile the system's module").
  3. Providers per value: two fail, naming the value and both systems; a consumed value without a provider fails,
     naming the value and its consumers.
  4. A `@Nullable` provider with a non-`@Nullable` consumer fails, naming the value and both systems.
  
  Systems are then created. After creation, `Values` turns each consumer whose provider is in the same group (both
  `group()` non-null and equal) into a provider-before-consumer edge, from the provider's system to the consumer's.
- **`Schedule`** gains these edges as an input beside the constraints: they join the graph as explicit edges. A cycle
  through one names the value in the message: `a.B#provide -(provides x.V)-> c.D#consume -> ... -> a.B#provide`.
  Standalone systems have no edges (Milestone 5).
- **`EngineContext.value`**: returns the merged descriptor; ISE after build.

### Unit tests

The milestone's runtime unit tests in `ecs/src/test`, with hand-written contributions, descriptors and systems:
descriptor merge (two descriptors for one value); kind and type mismatch messages, raised before any factory runs (a
contribution whose `create` fails the test); a use with no descriptor, likewise; one provider, two providers, no
provider, the nullness check; provider edges in `Schedule`, a provider placed after its consumer by the tie-break
moving before it, and a provider in a later phase than its consumer reported as a cycle naming the value; an engine
with no value built with the `@Default` set.

## Step 2: processor (`ecs-processor`)

- **`ValueStep`** (annotation types marked `@ValueAnnotation`, used or not, through `annotations()`): the
  milestone's declaration checks, each reported on the annotation type (`attribute("value")` for a `T` at fault):
  `void`; a generic type (its declaration has type parameters; an array of one too); a component (marked `@Component`
  or with a generated descriptor), `Store`, `Query`, `World` or `Commands`; a `T` not accessible from the annotation's
  package (`MoreElements` accessibility, the array's element type for arrays); `@Retention(SOURCE)`; a `@Target`
  without `METHOD` or without `PARAMETER`; marked also `@GroupingAnnotation`, `@PhaseAnnotation` or
  `@AspectAnnotation`. No `@Target` and array types are accepted. Generation of `$V$$Value` as in the contract.
- **A placement step** (`metaAnnotations()` on `@ValueAnnotation`): a value annotation on an element that is neither a
  system method nor a parameter of one (a field, a type, a constructor parameter, a non-system method or its
  parameter) is an error on the annotation. A system method is one carrying a group, a phase or `@Standalone`
  annotation, as Milestones 4 and 5 define it.
- **`HostStep`** learns:
  - providers: a value annotation on a system method; the method must be a no-entity system (Milestone 4's kind rule)
    returning exactly `T` (`isSameType`; `float` for `float.class`), with `@Nullable` allowed on a reference return
    and rejected on a primitive one; one value annotation per method; a provider taking its own value is an error;
    a non-void system without a value annotation keeps its Milestone 1 error, reworded to mention value annotations;
  - consumers: a parameter carrying a value annotation is a `ValueParameter` (a new `SystemParameter`), of exactly
    `T`; with `@Delta`, `@EntityId` or `@Read`, or a second value annotation, it is an error; Milestone 3's
    `@Nullable` check accepts a reference value parameter and rejects a primitive one;
  - the system's value uses, for the contribution's `values()`.
- **Providers in one compilation**: gathered across rounds; at `processingOver`, two providers of one value whose
  hosts both carry no annotation meta-annotated `be.imgn.inject.ConditioningAnnotation` are an error on the later one
  by (host binary name, declaration index), naming both. A conditional provider beside any other compiles.
- **Compile-time cycles**: provider-before-consumer edges within a group join Milestone 4's `processingOver` graph;
  the cycle message names the value as the runtime's does.
- **Generation**: the contribution's `values()` and slot locals, the system constructor's slot arguments and fields,
  the provider's `slot.set(...)` and the consumer's reads, as in the contract.
- **Tests**: the milestone's processor tests (declaration, providers, consumers, placement, order), the runtime types
  in the test stubs (`ValueAnnotation`, the slot classes, `ValueDescriptor`, `ValueUse`, `SystemContribution.values`,
  `EngineContext.value`, inject's `ConditioningAnnotation`); generated descriptors, contributions and systems for
  every primitive kind, a reference type and an array type compile under `-Xlint:all -Werror` with no unchecked cast;
  a test reading the generated sources of every primitive kind asserts no wrapper type (`Float`, `Integer`, ...) and
  no `Provider` appears; an interval consumer reads its slot after the interval check.

## Step 3: end to end (`ecs-tests`)

Every end-to-end test of the milestone, in a package of its own, `be.imgn.ecs.tests.values`, with the vision's
`Interpolation`, `Sprites`, `Cameras` and `Culling` hosts, `RenderAlpha`, `ActiveCamera`, `Previous`, `Sprite`,
`Camera`, `Scene` and `FixedStep`, and one value per primitive kind:

- An engine with no value annotation builds (the `@Default` set); the tests of Milestones 1 to 5 still pass.
- Flow from a provider to consumers in the same group (same phase, later phase), in another group, from a standalone
  provider ticked on its own and a grouped provider ticked on its own; an interval provider stores only when it fires;
  a deactivated provider leaves the last value.
- An interval non-`@Nullable` reference consumer does not throw on ticks it does not fire, before the first
  provision.
- The provider runs before its consumers when the tie-break would place it after them.
- Initial values and nullness: `0`/`false`, `null`, the ISE naming the value (with the tick's failure semantics), a
  `@Nullable` provider returning `null`, a non-`@Nullable` provider returning `null`.
- Separately compiled cases through `IsolatedFixture`: two providers in two modules; a consumer whose provider's
  module is absent; a `@Nullable T` provider with a non-`@Nullable` consumer; a value annotation recompiled with
  another reference type, with another primitive kind (`float` to `int`), and with a stale provider; a consumer in an
  earlier phase than its provider across modules (a cycle); a provider, and a consumer, whose value annotation's
  module is absent, failing before any factory runs (no `NoClassDefFoundError` reaches the user).
- Compile-error tests that need the runtime annotations.
- `ZeroAllocationTest` extended with the milestone's workload, exactly 0 bytes.

## Step 4: benchmarks (`ecs-benchmarks`)

- **New:** `ProvidedValueBenchmark`, `ObjectValueBenchmark`, `ProviderDispatchBenchmark`, with the milestone's
  workloads, methods, baselines and thresholds, each with its allocation test in `src/test` (exactly 0 bytes per
  thread). `Sprite` and `Previous` join the benchmark components in both shapes; the report tool learns the new
  ratios, the `hostField` ratios and the thresholds.
- **`OrderBenchmark`** gains `@Param providerEdges` and keeps its time gate.
- **Non-regression:** `IterationBenchmark`, `GroupOverheadBenchmark` and `NoEntitySystemBenchmark` on the build
  before this milestone and after, same machine and settings: after / before ≥ 0.95, since generated systems and
  engine build change.
- **Full run:** the same machine and JMH settings as Milestone 5. Results go to `docs/benchmarks/milestone-6.md`.

## Step 5: records

- `docs/benchmarks/milestone-6.md`, `docs/PROGRESS.md`.
- [DECISIONS.md](../DECISIONS.md) lines, and an amendment to `provided-values` for the decisions below that it does
  not cover.
- The milestone's API sketch amended where the code differs.

## Decisions taken by this plan

1. **Value uses are keyed by (host, method)**, not added to `SystemInfo`: the checks run before any factory, when no
   `SystemInfo` exists yet, and `values()` returns strings only, so calling it never loads a class of an absent
   module.
2. **The checks live in one internal `Values` class** run before the factories, and provider edges are computed after
   creation from the same uses; `Schedule` takes them as plain edges with a label for messages.
3. **One slot local per value per contribution**: two systems of one host consuming one value share the cast.
4. **A non-`@Nullable` reference read is checked in generated code**, with the message as a constant: one compare per
   run, no helper call, and the generated method stays self-contained.
5. **Type names are compared as strings** (binary names, primitive names, `[]` suffixes), produced the same way by the
   descriptor and the use, so a recompiled annotation and a stale system differ exactly when their types do.
6. **Conditional providers are recognized by inject's `ConditioningAnnotation`** on the host, read by binary name, so
   the processor needs no inject dependency.
7. **The end-to-end hosts live in `be.imgn.ecs.tests.values`**, as Milestones 4 and 5's examples have their own
   packages.
8. **Both runtime and processor branches merge in either order**: neither breaks the other's build (Order of work).

## Exit

- `./mvnw clean verify` passes from a local repository holding no `be.imgn.ecs` artifact.
- Every test the milestone lists passes; every processor check has its compile-error test.
- Every allocation test reads exactly 0 bytes.
- Every benchmark meets its threshold, and the non-regression ratios hold.
- An implementation review by a separate agent, its blockers and majors fixed.

## Runtime notes for the processor

Step 1 implemented the contract as written; what the generated code and the processor's messages must match:

- The slot classes, `ValueDescriptor`, `ValueUse`, `SystemContribution.values()` and `EngineContext.value(String)` have
  exactly the contract's signatures. `context.value` returns the `ValueDescriptor` itself, so the contribution casts
  it to the generated `$V$$Value` and calls its `slot()`.
- The engine compares a use with its descriptor by `kind` (`==`) and `type` (`equals`), so both sides must spell the
  type identically (binary name, primitive name, or component binary name plus `[]` per dimension).
- The engine maps every `ValueUse` to the system with the same `host` and `method` among the systems the
  contributions created; a use naming a system its contribution does not create fails engine build. `values()` must
  therefore list exactly the created systems' uses, a standalone system's included.
- Provider edges join a provider to each consumer whose `SystemInfo.group()` equals the provider's, across the
  group's phases; standalone systems (null group) get none.
- A cycle through a provider edge reads, at engine build:
  `Ordering cycle in group G: a.A#provide -(provides v.V)-> b.B#consume -> exit of G -> entry of P -> a.A#provide`.
  The compile-time cycle message labels a provider edge the same way, ` -(provides V)-> `, in its own naming of
  systems.
- `Values` (engine-internal, public for the benchmarks) runs the checks in the order of step 1; `Schedule` gained a
  constructor taking `Collection<Schedule.ValueEdge>`, and `Values.edges(List<SystemInfo>)` derives them, which
  `OrderBenchmark`'s `providerEdges` variant times.
