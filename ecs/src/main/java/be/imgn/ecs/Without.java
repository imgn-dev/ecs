package be.imgn.ecs;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Excludes the entities that have any of these components from those a system runs on, or a [Query] parameter
/// iterates.
///
/// A component both required and excluded, by any source, makes the aspect impossible, which is a compile error.
///
/// @since 0.1.0
@Retention(CLASS)
@Target({METHOD, PARAMETER})
public @interface Without {

    /// Returns the components.
    ///
    /// @return the component types, at least one; tags are allowed
    /// @since 0.1.0
    Class<?>[] value();
}
