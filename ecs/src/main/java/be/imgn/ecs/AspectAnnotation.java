package be.imgn.ecs;

import static java.lang.annotation.ElementType.ANNOTATION_TYPE;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Marks an annotation type as a reusable aspect: putting it on a system method, or on a [Query] parameter, adds
/// its components as [With], [Without] and [WithAny] would.
///
/// ```java
/// @AspectAnnotation(with = Enemy.class, without = {Frozen.class, Dead.class})
/// @Target({ElementType.METHOD, ElementType.PARAMETER})
/// public @interface ActiveEnemy {}
///
/// @Simulation
/// @ActiveEnemy
/// void think(Brain brain, @Read Position position) { ... }
/// ```
///
/// At least one element must name a component: an aspect annotation whose three elements are empty is a compile
/// error.
///
/// @since 0.1.0
@Retention(CLASS)
@Target(ANNOTATION_TYPE)
public @interface AspectAnnotation {

    /// Returns the required components, as [With] gives them.
    ///
    /// @return the required component types
    /// @since 0.1.0
    Class<?>[] with() default {};

    /// Returns the excluded components, as [Without] gives them.
    ///
    /// @return the excluded component types
    /// @since 0.1.0
    Class<?>[] without() default {};

    /// Returns the alternative components, as [WithAny] gives them.
    ///
    /// @return the alternative component types
    /// @since 0.1.0
    Class<?>[] withAny() default {};
}
