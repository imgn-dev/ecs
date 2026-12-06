package be.imgn.ecs;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Requires components of the entities a system runs on, or a [Query] parameter iterates, without taking them
/// as parameters: tags, or data the system does not read.
///
/// On a system method, the components join those of its component parameters (except `@Nullable` ones) in the
/// aspect's required set; on a [Query] parameter, they make up the query's required set with its other aspect
/// annotations. Several sources of required components are united.
///
/// @since 0.1.0
@Retention(CLASS)
@Target({METHOD, PARAMETER})
public @interface With {

    /// Returns the components.
    ///
    /// @return the component types, at least one; tags are allowed
    /// @since 0.1.0
    Class<?>[] value();
}
