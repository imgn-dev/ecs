package be.imgn.ecs;

import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Marks a `float` system parameter that receives the delta given to [SystemGroup#tick(float)].
///
/// @since 0.1.0
@Retention(CLASS)
@Target(PARAMETER)
public @interface Delta {}
