package be.imgn.ecs;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// The shipped render group: drawing a frame, ticked once per frame with its phases [PreRender] and
/// [PostRender] around its main phase. Its systems never run in parallel with each other, since rendering APIs are
/// usually bound to one thread.
///
/// @since 0.1.0
@GroupingAnnotation(parallel = false)
@Retention(CLASS)
@Target(METHOD)
public @interface Render {}
