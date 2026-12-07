package be.imgn.ecs;

import static java.lang.annotation.ElementType.ANNOTATION_TYPE;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Annotation;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Marks an annotation type as a phase of a group: a method annotated with it is a system of that group, run in the
/// phase's place within the group's tick.
///
/// A phase is one of the three ways to declare a system, beside a [GroupingAnnotation] group and [Standalone]; there
/// is no `@System` annotation, since the name would shadow `java.lang.System`. The
/// [package documentation][be.imgn.ecs] lists the three ways, and the guide explains them in
/// [Declaring systems](https://imgn.dev/ecs/systems.html#declaring-systems).
///
/// ```java
/// @PhaseAnnotation(group = Update.class, after = PostUpdate.class)
/// @Target(ElementType.METHOD)
/// public @interface LateUpdate {}
///
/// class Followers {
///     @LateUpdate
///     void follow(Follower follower, @Read Position position) { ... }   // after every @PostUpdate system
/// }
/// ```
///
/// A phase orders whole sets of systems: every system of a phase runs before every system of a phase it is
/// [#before()], even when the phase has no system. The group annotation itself stands for the group's main phase.
/// Two phases with no order between them impose none on their systems. A phase is part of its group's tick:
/// [Engine#systems(Class)] takes the group, not the phase.
///
/// `ecs-processor` generates a descriptor beside each phase annotation, which the engine needs: a phase compiled
/// without it fails engine build when a system uses it.
///
/// @since 0.1.0
@Retention(CLASS)
@Target(ANNOTATION_TYPE)
public @interface PhaseAnnotation {

    /// Returns the group this phase belongs to.
    ///
    /// @return a group annotation, an annotation type marked [GroupingAnnotation]
    /// @since 0.1.0
    Class<? extends Annotation> group();

    /// Returns the phases this one runs before.
    ///
    /// @return the group itself, for its main phase, or other phases of the group
    /// @since 0.1.0
    Class<? extends Annotation>[] before() default {};

    /// Returns the phases this one runs after.
    ///
    /// @return the group itself, for its main phase, or other phases of the group; [#before()] and this have at
    /// least one entry between them
    /// @since 0.1.0
    Class<? extends Annotation>[] after() default {};
}
