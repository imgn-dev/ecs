package be.imgn.ecs;

import static java.lang.annotation.ElementType.ANNOTATION_TYPE;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Marks an annotation type as a provided value of type [#value()]: one system provides it by returning it, and
/// later systems take it as a parameter carrying the same annotation.
///
/// ```java
/// @ValueAnnotation(float.class)
/// @Target({ElementType.METHOD, ElementType.PARAMETER})
/// public @interface RenderAlpha {}
///
/// public class Interpolation {
///     @PreRender
///     @RenderAlpha
///     float renderAlpha() { ... }    // the provider: a no-entity system returning the value
/// }
///
/// public class Sprites {
///     @Render
///     void place(Sprite sprite, @Read Position position, @RenderAlpha float alpha) { ... }   // a consumer
/// }
///
/// @ValueAnnotation(Camera.class)
/// @Target({ElementType.METHOD, ElementType.PARAMETER})
/// public @interface ActiveCamera {}
/// ```
///
/// - **Type.** `T` is a primitive type, an array type, or a non-generic reference type accessible from the
///   annotation's package, other than a component, [Store], [Query], [World] or [Commands]. The annotation type must
///   not have `SOURCE` retention, so providers and consumers in other modules see its type, and must target methods
///   and parameters (or name no `@Target` at all). It is not also a group, phase or aspect annotation.
/// - **Providers.** A provider is a no-entity system, grouped in any phase or [Standalone], interval or not,
///   annotated with the value annotation and returning exactly `T`, or `@Nullable T` for a reference type. Each run
///   stores the returned value. An engine has exactly one provider per value: two fail engine build, naming both, so
///   alternative providers under mutually exclusive inject conditions work. A provider never takes its own value.
/// - **Consumers.** A system takes the value as a parameter `@V T` (exactly `T`), read once per run into a local
///   passed to every call; an interval system reads it only on the ticks it runs. A consumed value with no provider
///   in the engine fails engine build, naming the value and its consumers.
/// - **Order.** Within a group, the provider runs before every consumer, whatever the tie-break would say; a
///   consumer in an earlier phase than its provider is a cycle, reported naming the value. Elsewhere, a consumer
///   reads the value most recently provided: from an earlier tick, from another group, or from a system's own tick.
/// - **Initial value and nullness.** Until the first provision, the value is its type's default (`0`, `false`,
///   `null`). A reference parameter is non-null unless declared `@Nullable`: a non-`@Nullable` consumer that reads
///   `null`, before the first provision or after a provider returned `null` against its declaration, throws
///   [IllegalStateException] naming the value. A provider returning `@Nullable T` fails engine build unless every
///   consumer is `@Nullable`.
/// - **Scope.** Values are transient: one slot per value and engine, held until the next provision, never
///   change-tracked, observed or serialized. A reference value is stored as is, not copied.
///
/// @since 0.1.0
@Retention(CLASS)
@Target(ANNOTATION_TYPE)
public @interface ValueAnnotation {

    /// Returns the value's type.
    ///
    /// @return the value's type: a primitive's class (`float.class`), an array class or a non-generic class
    /// @since 0.1.0
    Class<?> value();
}
