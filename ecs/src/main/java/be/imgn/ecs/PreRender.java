package be.imgn.ecs;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// The phase of the [Render] group that runs before its main phase.
///
/// @since 0.1.0
@PhaseAnnotation(group = Render.class, before = Render.class)
@Retention(CLASS)
@Target(METHOD)
public @interface PreRender {}
