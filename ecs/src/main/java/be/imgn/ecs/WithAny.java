package be.imgn.ecs;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Requires at least one of these components on the entities a system runs on, or a [Query] parameter iterates.
///
/// Several sources of alternatives are united into one set, of which an entity needs one. An aspect whose every
/// alternative is excluded is impossible, which is a compile error.
///
/// @since 0.1.0
@Retention(CLASS)
@Target({METHOD, PARAMETER})
public @interface WithAny {

    /// Returns the components.
    ///
    /// @return the component types, at least one; tags are allowed
    /// @since 0.1.0
    Class<?>[] value();
}
