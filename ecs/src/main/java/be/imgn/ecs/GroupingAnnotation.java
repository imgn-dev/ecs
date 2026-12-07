package be.imgn.ecs;

import static java.lang.annotation.ElementType.ANNOTATION_TYPE;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Marks an annotation type as a group: a method annotated with it is a system of that group, and the annotation
/// type is the group's key in [Engine#systems(Class)].
///
/// This is one of the three ways to declare a system, beside a [PhaseAnnotation] of a group and [Standalone]: there
/// is no `@System` annotation, since the name would shadow `java.lang.System` in every class that imports it.
/// Declare a group annotation and put it on the system methods:
///
/// ```java
/// @GroupingAnnotation
/// @Target(ElementType.METHOD)
/// public @interface Movement {}
///
/// class Physics {
///     @Movement
///     void move(Position position, Velocity velocity) { ... }
/// }
/// ```
///
/// The [package documentation][be.imgn.ecs] has the full example, and the guide explains it in
/// [Declaring systems](https://imgn.dev/ecs/systems.html#declaring-systems). `ecs` ships two groups, [Update] and
/// [Render], each with a phase before and after its main phase.
///
/// The systems of a group run one after the other when the group is ticked, in its defined order: every [Before]
/// and [After] constraint and every phase order holds, and among the systems free to run next, the one whose
/// declaring class has the lowest binary name, then the lowest declaration index in it, runs first.
///
/// @since 0.1.0
@Retention(CLASS)
@Target(ANNOTATION_TYPE)
public @interface GroupingAnnotation {

    /// Tells whether the group's systems may run in parallel with each other, when they do not conflict.
    ///
    /// It has no effect until a group's systems run on worker threads: they run one after the other on the thread
    /// that ticks the group.
    ///
    /// @return `false` to keep the group's systems on one thread
    /// @since 0.1.0
    boolean parallel() default true;
}
