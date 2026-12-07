package be.imgn.ecs;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Declares an observer of entity creations: the method runs for the entities created.
///
/// Component parameters and aspect annotations filter the entities. The observer runs after the round that created
/// the entity, against its current state, so its filters match only the components added in that round: those a
/// [Commands] buffer adds after `create`. A [World#create()] between ticks is a round of its own, so the entity has no
/// component when the observer sees it: an observer with a component parameter or [With] never runs for it.
///
/// ```java
/// @OnCreate
/// void created(@EntityId long entity) {
///     stats.created++;
/// }
/// ```
///
/// Observers are described in the [package documentation][be.imgn.ecs].
///
/// @since 0.1.0
@Retention(CLASS)
@Target(METHOD)
public @interface OnCreate {}
