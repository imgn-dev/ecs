# Provided values

Some values belong to no entity but are computed each tick and read by many systems: the interpolation factor of a
render tick, the active camera, the frame's input. A provided value is computed by one system, its provider, and
handed to the systems that declare it as a parameter, its consumers. The engine orders the provider first and keeps
the value in a slot of the exact type, so reading it costs a field read and no boxing.

## Declaring a value

A value is an annotation type marked [`@ValueAnnotation`](api:be.imgn.ecs.ValueAnnotation), which names the type of
the value:

```java
@ValueAnnotation(float.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface RenderAlpha {}
```

The type is a primitive, an array, or a non-generic class accessible from the annotation's package: a record or a
service of the game, never a component, a `Store`, a `Query`, the `World` or `Commands`. The annotation targets
methods and parameters, where providers and consumers carry it, and keeps the default `CLASS` retention or longer, so
modules compiled separately see it. The processor generates its descriptor beside it; a value annotation from a
module compiled without `ecs-processor` is a compile error where it is used.

## Providers

A provider is a no-entity system carrying the value annotation and returning exactly its type:

```java
@PreFrame
@RenderAlpha
float renderAlpha(@Delta float delta) {
    pending = (pending + delta) % STEP;
    return pending / STEP;
}
```

Each run stores the result in the value's slot. A provider may be in any group or phase, an interval system or
[standalone](handles-and-activation.md#standalone-systems); it may not consume its own value. A provider returning
another type is a compile error:

```java invalid
public class Fog {
    @PreFrame
    @RenderAlpha
    double renderAlpha() {
        return 0.5;
    }
}
```

```text
renderAlpha provides @RenderAlpha, whose value is a float, and returns double: return exactly float
```

An engine has exactly one provider per value. Two providers fail engine build, naming both, whether they are in one
module or in two; two providers in the same host are a compile error. Alternative providers under mutually
exclusive inject conditions work, since only one of them is ever in an engine.

## Consumers

A consumer takes the value as a parameter carrying the annotation, of exactly the value's type:

```java
@Frame
void place(Sprite sprite, @Read Position position, @Read Previous previous, @RenderAlpha float alpha) {
    sprite.x(previous.x() + (position.x() - previous.x()) * alpha);
}
```

The value is read once per run, into a local passed to every call, so a per-entity system sees one value for all
its entities. Within a group, the engine orders the provider before every consumer, whatever the declaration order
would give: `renderAlpha` runs before `place` because it must, not because `@PreFrame` comes first. A consumer in
an earlier phase than its provider is a cycle, which fails engine build naming the value. Elsewhere, in another
group or in a system's own tick, a consumer reads the value most recently provided.

A consumed value with no provider in the engine fails engine build, naming the value and its consumers, so a
missing module is found at startup rather than as a default value at runtime.

## Nullness and the first tick

Until its first provision, a value holds its type's default: `0`, `false` or `null`. A reference value is non-null
unless declared `@Nullable`, on the provider's return type and on the consumer's parameter:

```java
@PreFrame
@ActiveCamera
@Nullable
Camera active() {
    return following;
}
```

```java
@Frame
void cull(Sprite sprite, @Read Position position, @ActiveCamera @Nullable Camera camera) {
    sprite.visible(camera != null && Math.abs(position.x() - camera.x()) <= camera.halfWidth());
}
```

A provider declared `@Nullable` fails engine build unless every consumer is `@Nullable` too. A non-`@Nullable`
consumer that reads `null`, before the first provision or after a provider broke its declaration, throws
`IllegalStateException` naming the value, so a missing camera is reported where it is first needed.

Values are transient: one slot per value and engine, overwritten by each provision, never change-tracked, observed
or written to a snapshot. A reference value is stored as is, not copied, so a provider handing out a mutable object
shares it with its consumers.
