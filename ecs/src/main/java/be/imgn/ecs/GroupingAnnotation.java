package be.imgn.ecs;

import static java.lang.annotation.ElementType.ANNOTATION_TYPE;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Marks an annotation type as a group: a method annotated with it is a system of that group, and the annotation
/// type is the group's key in [Engine#systems(Class)].
///
/// The systems of a group run one after the other when the group is ticked, ordered by the binary name of their
/// declaring class, then by their declaration order in it.
///
/// @since 0.1.0
@Retention(CLASS)
@Target(ANNOTATION_TYPE)
public @interface GroupingAnnotation {}
