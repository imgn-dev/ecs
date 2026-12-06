/// The public API of imgn ecs: components, systems, the engine and the world.
///
/// ## Declaring systems
///
/// There is no `@System` annotation: the name would shadow `java.lang.System` in every class that imports it. A
/// system is a method annotated with a *group annotation*: an annotation type that you declare yourself and mark
/// with [GroupingAnnotation]. That one annotation both marks the method as a system and names the system's group,
/// which [Engine#systems(Class)] returns and [SystemGroup#tick(float)] runs:
///
/// ```java
/// @GroupingAnnotation
/// @Target(ElementType.METHOD)
/// public @interface Movement {}
///
/// class Physics {
///     @Movement
///     void move(Position position, Velocity velocity, @Delta float delta) {
///         position.x(position.x() + velocity.x() * delta);
///     }
/// }
///
/// engine.systems(Movement.class).tick(delta);
/// ```
///
/// A system runs once per entity matching its aspect: every component parameter (except `@Nullable` ones), plus the
/// components of [With], [Without], [WithAny] and [AspectAnnotation] annotations on the method. A system without
/// component parameters needs a requirement in its aspect. [Query] parameters and [World#query(Aspect)] iterate
/// other sets of entities.
@NullMarked
package be.imgn.ecs;

import org.jspecify.annotations.NullMarked;
