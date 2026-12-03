package be.imgn.ecs;

import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Declares that a system only reads a component parameter.
///
/// The fields of a `@Read` component are not written back after the call. Writing through a `@Read` parameter is
/// unsupported: field writes are lost, and accessor writes reach storage, since accessors work on the columns
/// directly.
///
/// @since 0.1.0
@Retention(CLASS)
@Target(PARAMETER)
public @interface Read {}
