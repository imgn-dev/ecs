package be.imgn.ecs;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Declares an observer of a component's removals: the method runs for the entities that lost the component, by a
/// removal or by their destruction.
///
/// The observed component is the first component parameter, or the one [#value()] names, which is required when it
/// is a tag or not a parameter. Every component parameter is [Read]: the observer sees the values as they were just
/// before the removal, captured by the engine, and filters see the entity as it was then. A destroyed entity's
/// handle is dead when the observer runs: `World.isAlive` tells the cases apart.
///
/// ```java
/// @OnRemove
/// void lost(@Read Health health, @EntityId long entity, World world, Commands commands, Store<Corpse> corpses) {
///     if (world.isAlive(entity)) {
///         corpses.add(commands, entity);
///     }
/// }
/// ```
///
/// Observers are described in the [package documentation][be.imgn.ecs].
///
/// @since 0.1.0
@Retention(CLASS)
@Target(METHOD)
public @interface OnRemove {
    /// Returns the observed component, when it is not the first component parameter.
    ///
    /// @return the observed component type, or `void.class` for the first component parameter
    /// @since 0.1.0
    Class<?> value() default void.class;
}
