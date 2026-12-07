package be.imgn.ecs;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Declares an observer of entity destructions: the method runs for the entities destroyed.
///
/// Component parameters, all [Read], and aspect annotations filter the entities: the observer sees the values as they
/// were just before the destruction, captured by the engine, and the entity's handle is dead when it runs. The
/// [OnRemove] observers of each of the entity's components run before it, in the same round.
///
/// ```java
/// @OnDestroy
/// void died(@Read Position position, @EntityId long entity) {
///     stats.recordDeath(position.x(), position.y());
/// }
/// ```
///
/// Observers are described in the [package documentation][be.imgn.ecs].
///
/// @since 0.1.0
@Retention(CLASS)
@Target(METHOD)
public @interface OnDestroy {}
