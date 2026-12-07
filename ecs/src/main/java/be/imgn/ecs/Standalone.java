package be.imgn.ecs;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Declares a standalone system: a system outside every group, which runs only when its handle is ticked.
///
/// A standalone system is the third way to declare a system, beside a [GroupingAnnotation] group and a
/// [PhaseAnnotation] phase of a group; there is no `@System` annotation, since the name would shadow
/// `java.lang.System`. The [package documentation][be.imgn.ecs] shows all three ways, and the guide explains them in
/// [Declaring systems](https://imgn.dev/ecs/systems.html#declaring-systems).
///
/// ```java
/// class Navigation {
///     @Standalone
///     void rebuildPaths(@Read Position position, @Read Obstacle obstacle) { ... }
/// }
///
/// var paths = engine.system(Navigation.class, "rebuildPaths");
/// paths.tick(delta);   // runs once, then applies its commands
/// ```
///
/// It takes the parameters of any system, and is a per-entity, no-entity or [Interval] system by the same rules. It
/// belongs to no group's order, so it takes no group or phase annotation, no [Before], [After] or [Flush], and no
/// constraint can name it. [Engine#systems(Class)] does not take this annotation: tick the system through
/// [Engine#system(Class, String)].
///
/// @since 0.1.0
@Retention(CLASS)
@Target(METHOD)
public @interface Standalone {}
