package be.imgn.ecs;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Applies every structural change recorded so far in the tick right after the annotated system runs.
///
/// Without it, the [Commands] of a group's systems are applied at the end of the group's tick, so a system does not
/// see what earlier systems of the same tick recorded. After a `@Flush` system, the entities its group created up
/// to that point exist, with their components, and the following systems match them. Only systems take it.
///
/// @since 0.1.0
@Retention(CLASS)
@Target(METHOD)
public @interface Flush {}
