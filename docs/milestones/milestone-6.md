# Milestone 6: Provided values

## Scope

All of vision §7.19 and [provided-values](../decisions/provided-values.md):

- **Declaration**: `@ValueAnnotation(T.class)` on annotation types targeting methods and parameters, `T` a primitive
  or a non-generic reference type other than a component, `Store`, `Query`, `World` or `Commands`; not
  `SOURCE`-retained (vision §3.2 "Provided values", §7.19 "Declaration").
- **Value descriptors**: one generated `$RenderAlpha$$Value` per value annotation, contributed with `@IntoSet`, carrying
  the value's kind and type by binary name; generated systems record the value types they were compiled against, and
  engine build rejects a mismatch (vision §4.1, §4.2 step 1).
- **Providers**: no-entity systems, grouped in any phase or standalone, interval or not, annotated with the value
  annotation and returning exactly `T` (or `@Nullable T` for a reference type); each run stores the returned value
  (vision §7.19 "Providers").
- **Consumers**: system parameters `@V T`, exactly `T`, read once per run into a local; observers as consumers once
  Milestone 8 delivers observers (vision §7.19 "Consumers").
- **Engine-build checks**: exactly one provider per value in an engine, a provider for every consumed value, every
  consumer `@Nullable` when the provider returns `@Nullable T`, value types matching (vision §4.2 steps 1 and 3,
  §7.19).
- **Order**: within a group, provider-before-consumer edges join the explicit and phase constraints of the defined
  order; a consumer in an earlier phase than its provider is a cycle reported at engine build; elsewhere a consumer
  reads the value most recently provided, from an earlier tick, another group or a system's own tick (vision §7.9
  "Providers before consumers", §7.19 "Order").
- **Slots and nullness**: the slot holds the type's default until the first provision; a non-`@Nullable` reference
  consumer that runs before it throws `IllegalStateException`, one check per run; slots are final classes of
  `be.imgn.ecs.spi`, so a provision is one field store and a read one field load (vision §7.19 "Initial value",
  "Storage").
- **Scope**: values are transient, not change-tracked, observed or serialized (vision §7.19 "Scope").

## Non-goals

- Observers taking values: the generated batch method reads the slot once per batch; implemented and tested in
  Milestone 8, which delivers observers, together with the check rejecting a value annotation on an observer method.
- The value resource keyed by the value annotation in the access model (conflict edges), and visibility across
  workers: Milestone 11. In this milestone, groups run sequentially on the loop thread, so the provider edge suffices.
- Alternative providers under mutually exclusive inject conditions, end to end: the engine-build check that makes them
  work lands here, but a host excluded by a condition takes its systems with it only once conditions are copied onto
  contributions, in Milestone 13, which adds that test. The processor's distinction between conditional and
  unconditional providers lands here.
- Values in snapshots: never (vision §7.19 "Scope").

## Modules

- `ecs-processor`: a value step (annotation types marked `@ValueAnnotation`: checks, descriptor generation); the host
  step learns providers (return value stored into the slot) and value parameters (slot read once per run, null check
  for non-`@Nullable` references), records each value's binary name and compiled type in the system metadata, and
  emits provider-before-consumer edges for compile-time cycle detection within the compilation.
- `ecs`: `@ValueAnnotation`; `be.imgn.ecs.spi`: `ValueDescriptor`, `ValueKind`, the slot classes, and `Values` (the
  descriptors by name, handed to contribution factories); engine build: descriptor merge and type check, provider and
  consumer checks, provider edges in each group's order.
- `ecs-tests`: end-to-end and cross-compilation tests below; `ecs-benchmarks`: the benchmarks below.
- `ecs-testing`: unchanged.

## API sketch

```java
// be.imgn.ecs
@Retention(CLASS) @Target(ANNOTATION_TYPE)
public @interface ValueAnnotation { Class<?> value(); }

// be.imgn.ecs.spi (for generated code only)
public enum ValueKind { BOOLEAN, BYTE, SHORT, CHAR, INT, LONG, FLOAT, DOUBLE, OBJECT }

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
    protected ValueDescriptor(String value, ValueKind kind, String type) { ... }   // binary names
}

public final class Values {
    public ValueDescriptor descriptor(String value);   // engine build only; the descriptor of a value annotation
}
```

Slots expose final accessor methods instead of public fields: the parent's Checkstyle rejects public mutable fields
in `ecs`, and a final method of a final class inlines to the same field access.

Generated artifacts:

- `$RenderAlpha$$Value extends ValueDescriptor` (public final, in the annotation's package,
  `@IntoSet(ValueDescriptor.class)`), owning the value's slot with its exact type:

```java
public final class $ActiveCamera$$Value extends ValueDescriptor {
    private final ObjectValue<Camera> slot = new ObjectValue<>();
    public $ActiveCamera$$Value() { super("com.example.ActiveCamera", ValueKind.OBJECT, "com.example.Camera"); }
    public ObjectValue<Camera> slot() { return slot; }
}
```

  Descriptors are created for the engine when it is built (one injector, one engine), so each engine has one slot per
  value. A contribution factory obtains a slot with a checked cast to the descriptor's final class,
  `(($ActiveCamera$$Value) values.descriptor("com.example.ActiveCamera")).slot()`, so no generated code needs an
  unchecked cast to type `ObjectValue<Camera>`. Engine build compares the recorded types before it calls any factory.
- System classes: a provider's `run` ends with `slot.set(host.renderAlpha(...))` after the interval check, if any; a
  consumer's `run` starts with `float alpha = renderAlpha.get();` (plus `if (camera == null) throw ...` for a
  non-`@Nullable` reference) and passes the local to every call.

## Usage examples

A primitive value, as in the vision (§3.2):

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

public final class Sprites {
    @Render                                   // after the provider: @PreRender comes first, and provider edges too
    void place(Sprite sprite, @Read Position position, @Read Previous previous, @RenderAlpha float alpha) { ... }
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

- Milestone 1: generated system classes, contributions and their factories, engine build, `@Read` and the parameter
  checks this milestone extends.
- Milestone 3: jspecify `@Nullable` on parameters (here also on value parameters and provider return types).
- Milestone 4: no-entity and interval systems (providers are no-entity systems), the defined-order algorithm and phase
  nodes that provider edges join, compile-time and engine-build cycle reporting, and the retention check pattern this
  milestone applies to value annotations.
- Milestone 5: standalone providers and a system's own tick (a provider ticked alone updates its value; a consumer
  ticked alone reads the latest value); `@Standalone` system metadata.

## Prerequisites from gaia and inject

Used from the published gaia 0.1.2 and inject 0.1.1, all present in the published jars:

- gaia-processing: `AnnotatedElements.annotatedWith` for the `@ValueAnnotation` types; `Step.metaAnnotations()` and
  `ProcessingContext.annotationsAnnotatedWith` for value annotations on methods and parameters, from sources and
  class files; `AnnotationReader.type("value")`, which returns a primitive type for `float.class`; `MoreTypes.isType`
  and `ProcessingContext.isSameType` for the "exactly `T`" checks; `annotationsAnnotatedWith(host,
  "be.imgn.inject.ConditioningAnnotation")` to tell conditional from unconditional providers (inject's
  `@ConditioningAnnotation` is `RUNTIME`-retained, so it is visible on class files too).
- inject: `@IntoSet` for value descriptors; `@ConditioningAnnotation` as above.

Missing: none. Type-use `@Nullable` on return types is read with the standard `TypeMirror.getAnnotationMirrors()`, as
Milestone 3 does for parameters.

## Test requirements

Processor tests (gaia-processing-testing), one compile-error test per check:

- Declaration: `@ValueAnnotation(void.class)`; a generic type (`List.class`); a component, `Store`, `Query`, `World` or
  `Commands` type; `@Retention(SOURCE)`; a `@Target` that excludes methods or parameters.
- Providers: a value annotation on a per-entity system (component parameter, `@With`, an aspect); on a method that is
  not a system; a return type other than exactly `T` (`double` for a `float` value, a subtype or supertype of a
  reference `T`); `@Nullable` on a primitive return; a provider taking its own value; a non-void system without a value
  annotation; two value annotations on one method; two unconditional providers of one value in one compilation (two
  providers whose hosts carry conditioning annotations compile).
- Consumers: a parameter of another type than exactly `T`; a value annotation with `@Delta`, `@EntityId` or `@Read`;
  two value annotations on one parameter.
- Order: a provider-before-consumer cycle within one compilation (a consumer in `@PreUpdate` of an `@Update`
  provider; two providers consuming each other's values), the message naming the cycle.
- Generated descriptors and systems compile without warnings under `-Xlint:all -Werror`, with no unchecked cast, for
  every primitive kind and for a reference type.

Runtime unit tests (`ecs`): descriptor merge by name; type and kind mismatch messages naming the value, the system and
both types; provider edges in the order algorithm, including a provider in a later phase than its consumer.

End-to-end tests (`ecs-tests`):

- Each primitive kind and a reference type flow from a provider to consumers in the same group, later phase and same
  phase; consumers in another group read the latest value; a standalone provider ticked on its own and a grouped
  provider ticked on its own update the value; an interval provider stores only on the ticks it runs.
- The provider runs before its consumers in a group, even when the tie-break would place it after them.
- Until the first provision, a primitive consumer reads `0`/`false`, a `@Nullable` reference consumer reads `null`, and
  a non-`@Nullable` reference consumer throws `IllegalStateException` naming the value (the tick's failure semantics
  apply).
- Engine build fails, naming the value: two providers compiled separately and both on the path; a consumer without a
  provider (its provider's module absent); a `@Nullable T` provider with a non-`@Nullable` consumer; a value annotation
  recompiled with another type while its consumer was not; a consumer in an earlier phase than its provider across
  modules (a cycle).
- Values are absent from `World` state: no stamp, no observer event, no snapshot field (checked again by Milestones 7, 8
  and 12 as they land).

## Acceptance criteria

### Functional

- Every test above passes in `./mvnw verify`; generated code compiles warning-free under the parent's flags.
- No boxing anywhere on the provision and consumption paths: generated code references only the slot classes, never a
  wrapper type or `Provider`, verified by a test that inspects the generated sources of every primitive kind.

### Performance

Benchmarks in `ecs-benchmarks`; ratios against the flyweight-structured hand-written baseline, the idiomatic-baseline
ratio reported with JVM, CPU and core count:

- `ProvidedValueBenchmark`: the vision's `Interpolation`/`Sprites` pair, a `@PreRender` float provider and a `@Render`
  per-entity consumer (`Sprite`, `@Read Position`, `@Read Previous`) over 10k, 100k and 1M entities. Baseline: the
  hand-written flyweight loop reading the float from a final holder once per run. Gate: ≥ 0.98 at each size.
- `ObjectValueBenchmark`: the `Culling` consumer with a non-`@Nullable` `Camera` value over 100k entities (the null
  check once per run), and with a `@Nullable` one. Baseline as above with an object holder. Gate: ≥ 0.98.
- `ProviderDispatchBenchmark`: 16 providers of different kinds and 16 no-entity consumers in one group, one tick per
  op. Baseline: the same calls hand-written through an array of final subclasses with the same holders. Gate: ≥ 0.90.
- Engine build is not on the hot path: Milestone 4's `OrderBenchmark` gains a variant with one provider edge per
  system and keeps its gate (under 10 ms for 10,000 systems); allocation reported only.
- `gc.alloc.rate.norm` < 0.01 B/op for every tick benchmark in steady state.
- The exact zero-allocation test in `ecs-tests` is extended: over N ticks with primitive and reference values,
  providers in an earlier phase, in another group, standalone (ticked on their own) and interval providers, the loop
  thread allocates zero bytes.
