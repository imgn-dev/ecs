package be.imgn.ecs;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Declares an observer of a component's additions: the method runs for the entities that gained the component.
///
/// The observed component is the first component parameter, or the one [#value()] names, which is required when it
/// is a tag or not a parameter. The other component parameters and the aspect annotations ([With], [Without],
/// [WithAny], [AspectAnnotation] annotations, [Changed], [Added]) filter the entities. The observer sees the current
/// values, and writes back those of the components it does not read with [Read].
///
/// ```java
/// @OnAdd
/// @With(Enemy.class)
/// void scale(Health health) {
///     health.points = (int) (health.points * difficulty.factor());
/// }
/// ```
///
/// An addition is an event when the entity did not hold the component just before: overwriting a component it holds
/// is not, nor is a value write. Between ticks, the observers of a `World` or `Store` call run before the call
/// returns; during a tick, at the flush that applies the change. Observers are described in the
/// [package documentation][be.imgn.ecs].
///
/// @since 0.1.0
@Retention(CLASS)
@Target(METHOD)
public @interface OnAdd {
    /// Returns the observed component, when it is not the first component parameter.
    ///
    /// @return the observed component type, or `void.class` for the first component parameter
    /// @since 0.1.0
    Class<?> value() default void.class;
}
