package be.imgn.ecs;

import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Marks a `long` system parameter that receives the handle of the entity the system is called for.
///
/// @since 0.1.0
@Retention(CLASS)
@Target(PARAMETER)
public @interface EntityId {}
