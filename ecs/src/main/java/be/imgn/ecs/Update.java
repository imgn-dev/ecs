package be.imgn.ecs;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// The shipped update group: the simulation step of a game loop, ticked once per update with its phases
/// [PreUpdate] and [PostUpdate] around its main phase.
///
/// @since 0.1.0
@GroupingAnnotation
@Retention(CLASS)
@Target(METHOD)
public @interface Update {}
