# Milestone 6: Provided values

## Scope

All of vision §7.19 and [provided-values](../decisions/provided-values.md):

- **Declaration**: `@ValueAnnotation(T.class)` on annotation types targeting methods and parameters, `T` a primitive
  or a non-generic reference type other than a component, `Store`, `Query`, `World` or `Commands`; not
  `SOURCE`-retained (vision §3.2 "Provided values", §7.19 "Declaration"). Cases the vision leaves open, decided here:
  a value annotation without `@Target` is accepted (it applies to every declaration context); an array `T`
  (`int[].class`) is a non-generic reference type; a `T` not accessible from the annotation's package is rejected
  (its descriptor could not name it); an annotation type marked both `@ValueAnnotation` and `@GroupingAnnotation`,
  `@PhaseAnnotation` or `@AspectAnnotation` is rejected; a value annotation on any element other than a system method
  or a system parameter (a parameter of an `@Inject` constructor, a field, a type, say) is rejected.
- **Value descriptors**: one generated `$RenderAlpha$$Value` per value annotation, contributed with `@IntoSet`, carrying
  the value's kind and type by binary name; each generated contribution lists, as constants readable without creating
  its systems, the values its systems provide and consume with the kind and type they were compiled against; engine
  build compares them with the descriptors before it calls any contribution factory and rejects a mismatch, or a
  value use whose value has no descriptor (the annotation's module absent), naming the value and the system (vision
  §4.1, §4.2 step 1). `Engine` receives the descriptors as a `Set<ValueDescriptor>` dependency with a
  `@Default` empty provider, as Milestone 1 does for the component and contribution sets: `ecs` ships no value
  annotation, so the set is empty in an application without one (unlike Milestone 4's phase set, which always holds
  the four shipped phases).
- **Providers**: no-entity systems, grouped in any phase or standalone, interval or not, annotated with the value
  annotation and returning exactly `T` (or `@Nullable T` for a reference type); each run stores the returned value
  (vision §7.19 "Providers").
- **Consumers**: system parameters `@V T`, exactly `T`, read once per run into a local, after the interval check of an
  interval system; observers as consumers once Milestone 8 delivers observers (vision §7.19 "Consumers").
- **Engine-build checks**: exactly one provider per value in an engine, a provider for every consumed value, every
  consumer `@Nullable` when the provider returns `@Nullable T`, value types matching (vision §4.2 steps 1 and 3,
  §7.19). All of them run on the contributions' value lists, before any factory: the provider checks of the vision's
  step 3 move ahead of the factories (step 2), so a failing build never loads a generated system class. From
  Milestone 13, they run only over the members that pass the `EngineConfig` filters, so value uses of excluded hosts or
  members are ignored.
- **Order**: within a group, provider-before-consumer edges join the explicit and phase constraints of the defined
  order; a consumer in an earlier phase than its provider is a cycle reported at engine build; elsewhere a consumer
  reads the value most recently provided, from an earlier tick, another group or a system's own tick (vision §7.9
  "Providers before consumers", §7.19 "Order").
- **Slots and nullness**: the slot holds the type's default until the first provision; a non-`@Nullable` reference
  consumer that reads `null` (before the first provision, or after a provider returned `null` against its declaration)
  throws `IllegalStateException` naming the value, one check per run; slots are final classes of `be.imgn.ecs.spi`, so
  a provision is one field store and a read one field load (vision §7.19 "Initial value", "Storage").
- **Scope**: values are transient, not change-tracked, observed or serialized (vision §7.19 "Scope").

**Why slots live in value descriptors** (vision §4.2 step 1, §7.19 "Storage"). Each slot is a final field of its
value descriptor, which inject creates as a `@Singleton` of the engine's injector during engine build; since one
injector holds one engine (§7.18), each engine has exactly one slot per value. The descriptor's final class knows the
slot's exact type (`ObjectValue<Camera>`), so neither the runtime nor generated code needs an unchecked cast to hand
out a typed slot.

## Non-goals

- Observers taking values: the generated batch method reads the slot once per batch; implemented and tested in
  Milestone 8, which delivers observers, together with the check rejecting a value annotation on an observer method.
- The value resource keyed by the value annotation in the access model (conflict edges), and visibility across
  workers: Milestone 11. In this milestone, groups run sequentially on the loop thread, so the provider edge suffices.
- Alternative providers under mutually exclusive inject conditions, end to end: the engine-build check that makes them
  work lands here, but a host excluded by a condition takes its systems with it only once conditions are copied onto
  contributions, in Milestone 13, which adds that test. The processor's distinction between conditional and
  unconditional providers lands here: two unconditional providers in one compilation are an error; a conditional and
  an unconditional one compile, and fail engine build when the condition holds.
- Tests that values never reach entity state as it gains features: no stamp (Milestone 7), no observer event
  (Milestone 8), no snapshot field (Milestone 12).

## Modules

- `ecs-processor`: a value step (annotation types marked `@ValueAnnotation`: checks, descriptor generation); the host
  step learns providers (return value stored into the slot) and value parameters (slot read once per run, null check
  for non-`@Nullable` references), lists each system's value uses in its contribution, and emits
  provider-before-consumer edges for compile-time cycle detection within the compilation; value annotations on any
  element other than a system method or a system parameter are rejected. Milestone 3's check rejecting `@Nullable` on
  a non-component parameter now accepts it on a reference value parameter, and still rejects it on a primitive one.
- `ecs`: `@ValueAnnotation`; `be.imgn.ecs.spi`: `ValueDescriptor`, `ValueUse`, the slot classes, `SystemContribution`
  and `EngineContext` extended; `Engine` gains a `Set<ValueDescriptor>` dependency, with a `@Provides @Default` empty
  provider beside Milestone 1's, whose factory joins the `provides` list of `module-info.java`; engine build:
  descriptor merge, the missing-descriptor, type, provider and consumer checks before the factories, provider edges in
  each group's order (Milestone 4's `Schedule`).
- `ecs-tests`: end-to-end and cross-compilation tests below; `ecs-benchmarks`: the benchmarks below.
- `ecs-testing`: unchanged.

## API sketch

```java
// be.imgn.ecs
@Retention(CLASS) @Target(ANNOTATION_TYPE)
public @interface ValueAnnotation { Class<?> value(); }

// be.imgn.ecs.spi (for generated code only)
public final class FloatValue {
    public float get() { ... }
    public void set(float value) { ... }
}
// BooleanValue, ByteValue, ShortValue, CharValue, IntValue, LongValue, DoubleValue likewise
public final class ObjectValue<T> {
    public @Nullable T get() { ... }
    public void set(@Nullable T value) { ... }
}

public abstract class ValueDescriptor {
    // kind: Milestone 1's ColumnKind (REFERENCE for any reference type); names below are binary names, or the
    // Java-language name for a primitive or an array type ("float", "int[]")
    protected ValueDescriptor(String value, ColumnKind kind, String type) { ... }
}

public record ValueUse(String host, String method, String value, ColumnKind kind, String type,
                       boolean provides, boolean nullable) { ... }   // nullable: the return or the parameter

public abstract class SystemContribution {
    // Milestone 1's create(EngineContext), plus:
    public List<ValueUse> values() { return List.of(); }   // constants; read at engine build before create
}

public interface EngineContext {
    // the methods of Milestones 1 to 5, plus:
    ValueDescriptor value(String binaryName);   // the descriptor of a value annotation; engine build only
}

// be.imgn.ecs.internal: the engine's @Inject constructor gains Set<ValueDescriptor>, defaulted like Milestone 1's sets
@Provides @Default static Set<ValueDescriptor> valueDescriptors() { return Set.of(); }
```

Slots expose final accessor methods instead of public fields: the parent's Checkstyle rejects public mutable fields
in `ecs`, and a final method of a final class inlines to the same field access. A value's kind reuses `ColumnKind`:
the eight primitive kinds plus one for references, the same distinction.

Generated artifacts:

- `$RenderAlpha$$Value extends ValueDescriptor` (public final, in the annotation's package, `@Singleton`,
  `@IntoSet(ValueDescriptor.class)`, `@Inject` constructor), owning the value's slot with its exact type:

```java
@Singleton
@IntoSet(ValueDescriptor.class)
public final class $ActiveCamera$$Value extends ValueDescriptor {
    private final ObjectValue<Camera> slot = new ObjectValue<>();

    @Inject
    public $ActiveCamera$$Value() { super("com.example.ActiveCamera", ColumnKind.REFERENCE, "com.example.Camera"); }

    public ObjectValue<Camera> slot() { return slot; }
}
```

- Contributions override `values()` with one `ValueUse` per provided or consumed value of each system (and, from
  Milestone 8, of each observer: `method` may name an observer method, for the same type check; Milestone 8 makes
  method names unique across a class's systems and observers, so `method` names one member). Their factory
  obtains a slot with a checked cast to the descriptor's final class,
  `(($ActiveCamera$$Value) context.value("com.example.ActiveCamera")).slot()`; engine build has already compared the
  kinds and types, so the cast and the `slot()` call cannot fail on a stale class (a `float` value recompiled as `int`
  would otherwise fail with `NoSuchMethodError` there, and a reference type change with `ClassCastException` at the
  first tick).
- System classes: a provider's `run` ends with `slot.set(host.renderAlpha(...))` after the interval check, if any; a
  consumer's `run` reads `float alpha = renderAlpha.get();` after the interval check (plus `if (camera == null) throw
  ...` for a non-`@Nullable` reference) and passes the local to every call.

### As built

Where the code differs from the sketch above ([plan](../plans/milestone-6.md), its runtime notes):

- Type names in `ValueDescriptor` and `ValueUse` are binary names, primitive names, or a component binary name plus
  `[]` per array dimension (not the Java-language name).
- `ValueUse(host, method, value, kind, type, provides, nullable)`; `SystemContribution.values()` returns `List.of()`
  by default; `EngineContext.value(String)` returns the descriptor, which the contribution casts to `$V$$Value`.
- The empty `Set<ValueDescriptor>` is a `@Provides @Default` binding, its factory in `ecs`'s `provides`.
- A value annotation with no `@Target`, or with an array type, is accepted; a `@Target` without both `METHOD` and
  `PARAMETER` names every missing kind.
- Cycle messages label a provider edge `" -(provides v.V)-> "` (engine build) or `" -(provides @V)-> "` (compile
  time); a cycle closed by provider edges suggests moving the consumer or the provider.
- The generated null check names the value by its binary name; an observer (Milestone 8) checks its values before
  `begin()`.

## Usage examples

These continue the vision's loop (§3.2 "Engine setup and the loop"): `engine`, `update` and `render` are declared
there. A primitive value, as in the vision (§3.2):

```java
@ValueAnnotation(float.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface RenderAlpha {}

public final class Interpolation {
    private final FixedStep step;

    @Inject
    public Interpolation(FixedStep step) {
        this.step = step;
    }

    @PreRender
    @RenderAlpha
    float renderAlpha() {
        return step.remainder() / step.length();
    }
}

@Component public class Previous { public float x, y; }   // the position before the last update tick

public final class Sprites {
    @Render                                   // after the provider: @PreRender comes first, and provider edges too
    void place(Sprite sprite, @Read Position position, @Read Previous previous, @RenderAlpha float alpha) { ... }
}
```

```java
while (running) {
    update.tick(updateDelta);
    render.tick(renderDelta);                   // renderAlpha, then place with that alpha
}
```

A reference value that may be absent, provided by a standalone system and consumed in another group:

```java
@ValueAnnotation(Camera.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface ActiveCamera {}

public final class Cameras {
    private final Scene scene;

    @Inject
    public Cameras(Scene scene) {
        this.scene = scene;
    }

    @Standalone
    @ActiveCamera
    @Nullable Camera selectCamera() { return scene.activeCamera(); }    // ticked by the loop on scene changes
}

public final class Culling {
    @Render
    void cull(Sprite sprite, @Read Position position, @ActiveCamera @Nullable Camera camera) {
        sprite.visible = camera != null && camera.sees(position);
    }
}
```

```java
var selectCamera = engine.system(Cameras.class, "selectCamera");
selectCamera.tick(0f);                          // before the first render tick
while (running) {
    update.tick(updateDelta);
    if (scene.cameraChanged()) {
        selectCamera.tick(0f);
    }
    render.tick(renderDelta);                   // cull reads the camera most recently provided
}
```

## Dependencies

- Milestone 1: generated system classes, contributions and their factories, `EngineContext`, `ColumnKind`, engine
  build, `@Read` and the parameter checks this milestone extends.
- Milestone 2: `Commands` and `Store` (types a value annotation may not name), the flushes the end-to-end groups
  run with.
- Milestone 3: jspecify `@Nullable` on parameters (here also on value parameters and provider return types); `Query`,
  another type a value annotation may not name.
- Milestone 4: no-entity and interval systems (providers are no-entity systems), the defined-order algorithm and phase
  nodes that provider edges join, compile-time and engine-build cycle reporting, and the retention check pattern this
  milestone applies to value annotations.
- Milestone 5: standalone providers and a system's own tick (a provider ticked alone updates its value; a consumer
  ticked alone reads the latest value); activation (a deactivated provider stores nothing); `@Standalone` system
  metadata.

## Prerequisites from gaia and inject

Used from the published gaia 0.2.0 and inject 0.2.0, all present in the published jars:

- gaia-processing: `AnnotatedElements.annotatedWith` for the `@ValueAnnotation` types; `Step.metaAnnotations()` and
  `ProcessingContext.annotationsAnnotatedWith` for value annotations on methods and parameters, from sources and
  class files; `AnnotationReader.type("value")`, which returns a primitive type for `float.class`; `MoreTypes.isType`
  and `ProcessingContext.isSameType` for the "exactly `T`" checks; `MoreElements` accessibility for `T`;
  `annotationsAnnotatedWith(host, "be.imgn.inject.ConditioningAnnotation")` to tell conditional from unconditional
  providers (inject's `@ConditioningAnnotation` is `RUNTIME`-retained, so it is visible on class files too). Binary
  names of the value annotation and of `T` come from `Elements.getBinaryName` (`ProcessingContext.elements()`).
- inject: `@IntoSet` and `@Singleton` for value descriptors (a `@Singleton` contribution resolves in the root
  injector); `@Provides` with `@Default` for the empty `Set<ValueDescriptor>` (bound only when no `@IntoSet`
  contribution claims the key, as Milestone 1 verifies); `@ConditioningAnnotation` as above.

Missing: none. Type-use `@Nullable` on return types is read with the standard `TypeMirror.getAnnotationMirrors()`, as
Milestone 3 does for parameters.

## Test requirements

Processor tests (gaia-processing-testing), one compile-error test per check:

- Declaration: `@ValueAnnotation(void.class)`; a generic type (`List.class`); a component, `Store`, `Query`, `World` or
  `Commands` type; a `T` not accessible from the annotation's package; `@Retention(SOURCE)`; a `@Target` that excludes
  methods or parameters; `@ValueAnnotation` with `@GroupingAnnotation`, `@PhaseAnnotation` or `@AspectAnnotation`.
  Accepted, with generated descriptors: no `@Target`; `int[].class`.
- Providers: a value annotation on a per-entity system (component parameter, `@With`, an aspect); on a method that is
  not a system; a return type other than exactly `T` (`double` for a `float` value, a subtype or supertype of a
  reference `T`); `@Nullable` on a primitive return; a provider taking its own value; a non-void system without a value
  annotation; two value annotations on one method; two unconditional providers of one value in one compilation. Two
  providers whose hosts carry conditioning annotations compile, and so do a conditional and an unconditional one.
- Consumers: a parameter of another type than exactly `T`; a value annotation with `@Delta`, `@EntityId` or `@Read`;
  two value annotations on one parameter; a value annotation on a parameter of a non-system method (an `@Inject`
  constructor); `@Nullable` on a primitive value parameter (`@RenderAlpha @Nullable float`). A `@Nullable` reference
  value parameter compiles.
- Placement: a value annotation declared without `@Target` placed on a field, and on a type.
- Order: a provider-before-consumer cycle within one compilation (a consumer in `@PreUpdate` of an `@Update`
  provider; two providers consuming each other's values), the message naming the cycle.
- Generated descriptors, contributions and systems compile without warnings under `-Xlint:all -Werror`, with no
  unchecked cast, for every primitive kind and for a reference type; contributions list every value use; an interval
  consumer reads its slot after the interval check.

Runtime unit tests (`ecs`): descriptor merge by name; kind and type mismatch messages naming the value, the system and
both types, raised before any factory runs; a value use whose value has no descriptor, likewise; provider and
consumer checks on value lists; provider edges in the order algorithm, including a provider in a later phase than its
consumer.

End-to-end tests (`ecs-tests`):

- An engine with no value annotation on the path builds and ticks (the `@Default` empty `Set<ValueDescriptor>`), and
  the end-to-end tests of Milestones 1 to 5 still pass.
- Each primitive kind and a reference type flow from a provider to consumers in the same group, later phase and same
  phase; consumers in another group read the latest value; a standalone provider ticked on its own and a grouped
  provider ticked on its own update the value; an interval provider stores only on the ticks it runs; a deactivated
  provider leaves the last value in place.
- An interval consumer with a non-`@Nullable` reference value, before the first provision, does not throw on ticks
  where it does not fire.
- The provider runs before its consumers in a group, even when the tie-break would place it after them.
- Until the first provision, a primitive consumer reads `0`/`false`, a `@Nullable` reference consumer reads `null`, and
  a non-`@Nullable` reference consumer throws `IllegalStateException` naming the value (the tick's failure semantics
  apply). A `@Nullable` provider returning `null` reaches its `@Nullable` consumers as `null`; a non-`@Nullable`
  provider returning `null` makes its non-`@Nullable` consumers throw the same exception.
- Engine build fails, naming the value: two providers compiled separately and both on the path; a consumer without a
  provider (its provider's module absent); a `@Nullable T` provider with a non-`@Nullable` consumer; a value annotation
  recompiled with another reference type while its consumer was not, the same with a primitive kind change (`float` to
  `int`), and the same with a stale provider; a consumer in an earlier phase than its provider across modules (a
  cycle); a provider, and a consumer, whose value annotation's module is absent (no descriptor), failing before any
  factory runs, so no `NoClassDefFoundError` reaches the user.

## Acceptance criteria

### Functional

- Every test above passes in `./mvnw verify`; generated code compiles warning-free under the parent's flags.
- No boxing anywhere on the provision and consumption paths: generated code references only the slot classes, never a
  wrapper type or `Provider`, verified by a test that inspects the generated sources of every primitive kind.

### Performance

Harness rules and method names of Milestone 1 (vision §8.5): a single-shape benchmark has `accessor` /
`accessorBaseline` and `field` / `fieldBaseline`, its threshold applies to each shape, and `accessor` / `field` is
reported; both report the ratios to `idiomaticBaseline`. A benchmark whose systems touch no component has no shape:
it uses the accessor names alone.

- **`ProvidedValueBenchmark`** (single-shape, both shapes): the vision's `Interpolation`/`Sprites` pair, a
  `@PreRender` float provider and a `@Render` per-entity consumer (`Sprite`, `@Read Position`, `@Read Previous`, in
  the benchmark's shape) over 10k, 100k and 1M entities. `accessorBaseline` and `fieldBaseline`: once per op, the
  provider computation storing its result into a final holder, then the hand-written loop of that shape reading the
  float from that holder once per run; `idiomaticBaseline`: the same around the direct-index loop. Thresholds:
  Milestone 1's, ≥ 0.90 / 0.95 / 0.95. The value's marginal cost is reported as the ratio of `accessor` to
  `accessorHostField` and of `field` to `fieldHostField`: the same engine tick, the provider storing a constant into
  a field of a shared injected holder that the consumer reads.
- **`ObjectValueBenchmark`** (single-shape, both shapes): the `Culling` consumer with a non-`@Nullable` `Camera` value
  over 100k entities (the null check once per run), and with a `@Nullable` one (`@Param nullable`). Baselines as
  above with an object holder. Threshold ≥ 0.95; the ratios to `accessorHostField` and `fieldHostField` reported
  likewise.
- **`ProviderDispatchBenchmark`** (no shape): 16 providers of different kinds and 16 no-entity consumers in one
  group, one tick per op. `accessorBaseline`: the same calls hand-written through an array of final subclasses with
  the same holders. Threshold ≥ 0.90.
- Engine build is not on the hot path: Milestone 4's `OrderBenchmark` gains a variant with one provider edge per
  system (`@Param providerEdges`) and keeps its gate (under 10 ms for 10,000 systems); allocation reported only.

Every tick benchmark's workload allocates exactly 0 bytes over N ticks after warm-up, counted per thread as Milestone
1's harness does ([benchmark-criteria](../decisions/benchmark-criteria.md)); JMH's `-prof gc` is not a criterion. The
exact zero-allocation test in `ecs-tests` is extended: over N ticks with primitive and reference values, providers
in an earlier phase, in another group, standalone (ticked on their own) and interval providers, the loop thread
allocates exactly 0 bytes.
