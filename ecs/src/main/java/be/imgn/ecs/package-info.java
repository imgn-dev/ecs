/// The public API of imgn ecs: components, systems, the engine and the world.
///
/// ## Declaring systems
///
/// There is no `@System` annotation: the name would shadow `java.lang.System` in every class that imports it. A
/// system is a method annotated with exactly one of these three; the first two both mark the method as a system and
/// name its group, the set of systems that [Engine#systems(Class)] returns and [SystemGroup#tick(float)] runs:
///
/// - a *group annotation*: an annotation type marked [GroupingAnnotation], such as the shipped [Update] and
///   [Render], or one you declare yourself; the system runs in the group's main phase:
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
/// - a *phase annotation*: an annotation type marked [PhaseAnnotation], such as the shipped [PreUpdate] and
///   [PostUpdate], or one you declare yourself; the system belongs to the phase's group and runs in the phase's place
///   within the group's tick:
///
/// ```java
/// @PhaseAnnotation(group = Update.class, after = PostUpdate.class)
/// @Target(ElementType.METHOD)
/// public @interface LateUpdate {}
///
/// class Followers {
///     @LateUpdate
///     void follow(Follower follower, @Read Position position) { ... }
/// }
///
/// engine.systems(Update.class).tick(delta);   // PreUpdate, Update, PostUpdate, then LateUpdate
/// ```
///
/// - [Standalone]: the system belongs to no group, and runs only when its handle, from
///   [Engine#system(Class, String)], is ticked:
///
/// ```java
/// class Navigation {
///     @Standalone
///     void rebuildPaths(@Read Position position, @Read Obstacle obstacle) { ... }
/// }
///
/// engine.system(Navigation.class, "rebuildPaths").tick(delta);
/// ```
///
/// A system runs once per entity matching its aspect: every component parameter (except `@Nullable` ones), plus the
/// components of [With], [Without], [WithAny] and [AspectAnnotation] annotations on the method. A system with no
/// such requirement is a no-entity system: it runs once per tick of its group, and takes only [Delta], [World],
/// [Commands], [Store] and [Query] parameters. [Interval] runs a system at most once per interval.
///
/// A group's systems run in its defined order: phases in their order, [Before] and [After] constraints, then the
/// declaring class's binary name and the declaration order. [SystemHandle] and [HostHandle] activate and deactivate
/// systems, and tick one on its own. [Query] parameters and [World#query(Aspect)] iterate
/// other sets of entities.
@NullMarked
package be.imgn.ecs;

import org.jspecify.annotations.NullMarked;
